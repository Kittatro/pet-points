package app.petpoints.infrastructure

import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

/*
 * How the app stays live without a document database
 * -----------------------
 * The database publishes only two tables to Realtime, `profiles` and `couples`
 * Every write bumps the `version` of the couple (or profile) it touches, so instead
 * of streaming every table, the app
 *   1. listens to ONE row per couple and ONE row for "me"  -> a "signal" (Flow<Unit>)
 *   2. re-runs the normal query (with its order and limit) each time the signal fires
 *
 * Simple, cheap (a couple generates a handful of events a day), and it can't leak another
 * couple's data since the realtime server applies the same row level security as the API
 */

private const val TAG = "PetPointsSync"

@Singleton
class RealtimeSignals @Inject constructor(private val supabase: SupabaseClient) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val shared = ConcurrentHashMap<String, Flow<Unit>>()
    private val channelCounter = AtomicInteger()

    /** Fires when my profile changes */
    fun profile(userId: String): Flow<Unit> = row(Db.PROFILES, userId)

    /** Fires when anything in this couple changes (balances, history, rewards, ...) */
    fun couple(coupleId: String): Flow<Unit> = row(Db.COUPLES, coupleId)

    /**
     * One realtime channel per row, shared by every screen, widget and worker watching it,
     * and closed 5 s after the last one stops (e.g. the app goes to the background)
     *
     * It also fires each time the channel (re)connects
     * After the network comes back, the app re-reads what it may have missed while offline
     */
    private fun row(table: String, id: String): Flow<Unit> = shared.getOrPut("$table:$id") {
        channelFlow {
            val realtime = supabase.realtime
            val channel = realtime.channel("$table-$id-${channelCounter.incrementAndGet()}")
            // Must be declared BEFORE subscribing as it tells the server what we listen to
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                this.table = table
                filter(Db.ID, FilterOperator.EQ, id)
            }
            try {
                launch { changes.collect { send(Unit) } }
                launch {
                    channel.status.filter { it == RealtimeChannel.Status.SUBSCRIBED }.collect { send(Unit) }
                }
                channel.subscribe()
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { runCatching { realtime.removeChannel(channel) } }
            }
        }
            .retryWhen { cause, attempt ->
                Log.w(TAG, "Realtime channel for $table failed, retrying", cause)
                delay((1_000L shl attempt.coerceAtMost(5).toInt()).coerceAtMost(30_000L).milliseconds)
                true
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(5_000))
    }
}

/**
 * Runs [fetch] once at the start, then again every time [signal] fires
 *
 * - A newer signal cancels a fetch still in flight (`transformLatest`)
 * - A failed fetch (no network...) is retried a few times
 * - If it still fails, the last good value simply stays on screen until the next signal
 * - Identical results are not emitted twice, so screens don't redraw for nothing
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> liveQuery(signal: Flow<Unit>, fetch: suspend () -> T): Flow<T> =
    signal
        .onStart { emit(Unit) }
        .transformLatest {
            val result = fetchWithRetry(fetch)
            if (result.isSuccess) emit(result.getOrThrow())
        }
        .distinctUntilChanged()

private suspend fun <T> fetchWithRetry(fetch: suspend () -> T): Result<T> {
    var attempt = 0
    while (true) {
        try {
            return Result.success(fetch())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (++attempt >= MAX_ATTEMPTS) {
                Log.w(TAG, "Read failed $attempt times, keeping the last value", e)
                return Result.failure(e)
            }
            delay((500L shl attempt).milliseconds) // 1 s, 2 s, 4 s
        }
    }
}

private const val MAX_ATTEMPTS = 4
