-- Security model
-- --------------------------------
--  * Every table has ROW LEVEL SECURITY on. The app may only READ rows it is allowed
--    to see (its own profile, the couple it belongs to and that couple's data).
--  * The app can NEVER write a table directly. Every write goes through one function,
--    `apply_writes`, which runs as the database owner (`security definer`) and checks
--    each operation by hand: "is the caller a member of this couple?", "is this their own
--    profile?", "are they trying to raise their own balance?"... A write either passes
--    every check and is committed as a whole, or nothing is written at all.
--  * Helper functions live in the `private` schema, which the API does not expose.
--
-- Live updates
-- ------------
--  Only two tables are published to Supabase Realtime: `profiles` and `couples`. Every
--  write that touches a couple bumps `couples.version` (and preset writes bump
--  `profiles.version`), so the app listens to one row per couple and re-reads what it
--  shows when that row changes. Cheap, and it never leaks another couple's data.

create schema if not exists private;
revoke all on schema private from public;

-- Tables

-- One row per person, `id` is the Supabase Auth user id
create table if not exists public.profiles (
    id            uuid primary key references auth.users (id) on delete cascade,
    display_name  text    not null default '',
    species       text    not null default 'PUPPY',
    couple_id     text,
    avatar_color  integer,
    version       bigint  not null default 0
);

-- One row per couple
create table if not exists public.couples (
    id           text primary key,
    invite_code  text        not null default '',
    member_ids   text[]      not null,
    members      jsonb       not null default '{}'::jsonb,
    balances     jsonb       not null default '{}'::jsonb,
    reconnect    jsonb,
    migration    jsonb,
    created_at   timestamptz not null default now(),
    version      bigint      not null default 0
);

-- Invite codes, never readable directly: see find_invite()
create table if not exists public.invites (
    code       text primary key,
    couple_id  text not null references public.couples (id) on delete cascade,
    keep       text,
    replacing  text
);

create table if not exists public.transactions (
    couple_id   text        not null references public.couples (id) on delete cascade,
    id          text        not null,
    owner_id    text,
    pet_id      text        not null,
    amount      integer     not null,
    reason      text        not null default '',
    kind        text        not null,
    created_at  timestamptz not null,
    primary key (couple_id, id)
);
create index if not exists transactions_by_date on public.transactions (couple_id, created_at desc);

create table if not exists public.rewards (
    couple_id    text    not null references public.couples (id) on delete cascade,
    id           text    not null,
    title        text    not null default '',
    description  text    not null default '',
    cost         integer not null default 0,
    approved     boolean not null default false,
    pending      jsonb,
    primary key (couple_id, id)
);

create table if not exists public.coupons (
    couple_id     text        not null references public.couples (id) on delete cascade,
    id            text        not null,
    reward_id     text        not null default '',
    title         text        not null default '',
    cost          integer     not null default 0,
    pet_id        text        not null,
    owner_id      text        not null,
    status        text        not null,
    redeemed_at   timestamptz not null,
    fulfilled_at  timestamptz,
    primary key (couple_id, id)
);
create index if not exists coupons_by_date on public.coupons (couple_id, redeemed_at desc);

-- Read access

alter table public.profiles     enable row level security;
alter table public.couples      enable row level security;
alter table public.invites      enable row level security;
alter table public.transactions enable row level security;
alter table public.rewards      enable row level security;
alter table public.coupons      enable row level security;

-- No direct writes from the app, ever (apply_writes does them)
revoke insert, update, delete, truncate on all tables in schema public from anon, authenticated;

grant usage on schema public to authenticated;
grant select on public.profiles, public.couples, public.transactions, public.rewards, public.coupons to authenticated;

-- "Am I a member of this couple?" Runs as owner so it can read `couples` itself.
create or replace function private.is_member(cid text) returns boolean
language sql stable security definer set search_path = '' as $$
    select exists (
        select 1 from public.couples c
        where c.id = cid and (select auth.uid())::text = any (c.member_ids)
    );
$$;
grant usage on schema private to authenticated;

drop policy if exists "own profile" on public.profiles;
create policy "own profile" on public.profiles
    for select to authenticated using (id = (select auth.uid()));

drop policy if exists "members read their couple" on public.couples;
create policy "members read their couple" on public.couples
    for select to authenticated using ((select auth.uid())::text = any (member_ids));

drop policy if exists "members read history" on public.transactions;
create policy "members read history" on public.transactions
    for select to authenticated using (private.is_member(couple_id));

drop policy if exists "members read rewards" on public.rewards;
create policy "members read rewards" on public.rewards
    for select to authenticated using (private.is_member(couple_id));

drop policy if exists "members read coupons" on public.coupons;
create policy "members read coupons" on public.coupons
    for select to authenticated using (private.is_member(couple_id));

-- invites have RLS on and no policy at all = nobody can list or read them directly

-- Private helpers

create or replace function private.deny(message text) returns void
language plpgsql as $$
begin
    raise exception '%', message using errcode = '42501'; -- insufficient_privilege
end;
$$;

-- Locks the couple row for the rest of the transaction and checks I'm in it
create or replace function private.require_member(cid text, me text) returns public.couples
language plpgsql security definer set search_path = '' as $$
declare
    c public.couples;
begin
    select * into c from public.couples where id = cid for update;
    if not found or not (me = any (c.member_ids)) then
        perform private.deny('Not a member of this couple');
    end if;
    return c;
end;
$$;

-- The one write entry point
--
-- `ops` is a JSON array, applied in order inside one transaction
--   [{"op": "record_transaction", "data": {...}}, {"op": "save_coupon", "data": {...}}]

create or replace function public.apply_writes(ops jsonb) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me        text := (select auth.uid())::text;
    item      jsonb;
    d         jsonb;
    cid       text;
    c         public.couples;
    inv       public.invites;
    member    jsonb;
    tx        jsonb;
    couples_touched text[] := '{}';
    users_touched   text[] := '{}';
begin
    if me is null then
        perform private.deny('Not signed in');
    end if;

    for item in select * from jsonb_array_elements(ops) loop
        d   := item -> 'data';
        cid := d ->> 'couple_id';

        case item ->> 'op'

        -- profile
        when 'save_profile' then
            if d ->> 'id' is distinct from me then perform private.deny('Not your profile'); end if;
            insert into public.profiles (id, display_name, species, couple_id, avatar_color)
            values (me::uuid, d ->> 'display_name', d ->> 'species', d ->> 'couple_id',
                    (d ->> 'avatar_color')::int)
            on conflict (id) do update
                set display_name = excluded.display_name,
                    species      = excluded.species,
                    couple_id    = excluded.couple_id,
                    avatar_color = excluded.avatar_color;
            users_touched := users_touched || me;

        -- pairing
        when 'create_couple' then
            member := d -> 'member';
            if member ->> 'id' is distinct from me then perform private.deny('You can only create a couple for yourself'); end if;
            insert into public.couples (id, invite_code, member_ids, members, balances)
            values (cid, d ->> 'invite_code', array[me],
                    jsonb_build_object(me, member - 'id'), jsonb_build_object(me, 0));
            insert into public.invites (code, couple_id) values (d ->> 'invite_code', cid);
            couples_touched := couples_touched || cid;

        when 'join_couple' then
            member := d -> 'member';
            if member ->> 'id' is distinct from me then perform private.deny('You can only join as yourself'); end if;
            select * into inv from public.invites where code = d ->> 'invite_code';
            if not found or inv.couple_id is distinct from cid or inv.keep is not null then
                perform private.deny('Invalid invite code');
            end if;
            select * into c from public.couples where id = cid for update;
            if not found or cardinality(c.member_ids) <> 1 or me = any (c.member_ids) then
                perform private.deny('This couple is already complete');
            end if;
            update public.couples
            set member_ids = member_ids || me,
                members    = members  || jsonb_build_object(me, member - 'id'),
                balances   = balances || jsonb_build_object(me, 0)
            where id = cid;
            delete from public.invites where code = inv.code;
            couples_touched := couples_touched || cid;

        when 'update_member' then
            member := d -> 'member';
            if member ->> 'id' is distinct from me then perform private.deny('You can only update yourself'); end if;
            perform private.require_member(cid, me);
            update public.couples set members = members || jsonb_build_object(me, member - 'id') where id = cid;
            couples_touched := couples_touched || cid;

        -- points
        when 'record_transaction' then
            c  := private.require_member(cid, me);
            tx := d -> 'transaction';
            if not ((tx ->> 'pet_id') = any (c.member_ids)) then
                perform private.deny('Unknown member');
            end if;
            if tx ->> 'owner_id' is not null and tx ->> 'owner_id' <> me then
                perform private.deny('You can only give points as yourself');
            end if;
            -- Nobody raises their own balance, the only change to your own points allowed
            -- here is spending them on a reward
            if tx ->> 'pet_id' = me
               and not (tx ->> 'kind' = 'REWARD_REDEEMED' and (tx ->> 'amount')::int <= 0) then
                perform private.deny('You cannot change your own balance');
            end if;
            insert into public.transactions (couple_id, id, owner_id, pet_id, amount, reason, kind, created_at)
            values (cid, tx ->> 'id', tx ->> 'owner_id', tx ->> 'pet_id', (tx ->> 'amount')::int,
                    coalesce(tx ->> 'reason', ''), tx ->> 'kind', (tx ->> 'created_at')::timestamptz);
            -- The row is locked (require_member), so two phones writing at once can't lose points
            update public.couples
            set balances = balances || jsonb_build_object(
                    tx ->> 'pet_id',
                    coalesce((balances ->> (tx ->> 'pet_id'))::int, 0) + (tx ->> 'amount')::int)
            where id = cid;
            couples_touched := couples_touched || cid;

        -- rewards and coupons
        when 'save_reward' then
            perform private.require_member(cid, me);
            insert into public.rewards (couple_id, id, title, description, cost, approved, pending)
            select cid, r.id, r.title, r.description, r.cost, r.approved, r.pending
            from jsonb_populate_record(null::public.rewards, d -> 'reward') r
            on conflict (couple_id, id) do update
                set title = excluded.title, description = excluded.description, cost = excluded.cost,
                    approved = excluded.approved, pending = excluded.pending;
            couples_touched := couples_touched || cid;

        when 'delete_reward' then
            perform private.require_member(cid, me);
            delete from public.rewards where couple_id = cid and id = d ->> 'reward_id';
            couples_touched := couples_touched || cid;

        when 'save_coupon' then
            perform private.require_member(cid, me);
            insert into public.coupons (couple_id, id, reward_id, title, cost, pet_id, owner_id, status, redeemed_at, fulfilled_at)
            select cid, r.id, r.reward_id, r.title, r.cost, r.pet_id, r.owner_id, r.status, r.redeemed_at, r.fulfilled_at
            from jsonb_populate_record(null::public.coupons, d -> 'coupon') r
            on conflict (couple_id, id) do update
                set status = excluded.status, fulfilled_at = excluded.fulfilled_at,
                    title = excluded.title, cost = excluded.cost;
            couples_touched := couples_touched || cid;

        else
            raise exception 'Unknown operation %', item ->> 'op';
        end case;
    end loop;

    -- Wake up the listeners (one realtime event per couple / person, whatever the batch size)
    update public.couples set version = version + 1 where id = any (couples_touched);
    update public.profiles set version = version + 1 where id::text = any (users_touched);
end;
$$;

-- Other entry points

-- Looks up one code
create or replace function public.find_invite(invite_code text)
returns table (couple_id text, keep text, replacing text)
language plpgsql stable security definer set search_path = '' as $$
begin
    if auth.uid() is null then perform private.deny('Not signed in'); end if;
    return query select i.couple_id, i.keep, i.replacing from public.invites i where i.code = invite_code;
end;
$$;

-- Only signed-in users may call the entry points
revoke execute on function public.apply_writes(jsonb)     from public, anon;
revoke execute on function public.find_invite(text)       from public, anon;
grant  execute on function public.apply_writes(jsonb)     to authenticated;
grant  execute on function public.find_invite(text)       to authenticated;

-- Private helpers, nobody calls them directly
-- The read policies call is_member as the signed-in user, so that one stays executable
revoke execute on all functions in schema private from public, anon, authenticated;
grant  execute on function private.is_member(text) to authenticated;

-- Realtime: publish the two "signal" tables
do $$
begin
    if not exists (select 1 from pg_publication_tables
                   where pubname = 'supabase_realtime' and tablename = 'profiles') then
        alter publication supabase_realtime add table public.profiles;
    end if;
    if not exists (select 1 from pg_publication_tables
                   where pubname = 'supabase_realtime' and tablename = 'couples') then
        alter publication supabase_realtime add table public.couples;
    end if;
end;
$$;