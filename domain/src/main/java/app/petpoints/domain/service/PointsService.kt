package app.petpoints.domain.service

import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.model.TransactionKind
import app.petpoints.domain.port.inbound.PointsUseCase
import app.petpoints.domain.port.outbound.Clock
import app.petpoints.domain.port.outbound.IdGenerator
import app.petpoints.domain.port.outbound.LedgerRepository
import app.petpoints.domain.port.outbound.UnitOfWork
import kotlinx.coroutines.flow.Flow

class PointsService(
    private val paired: PairedContext,
    private val ledger: LedgerRepository,
    private val unitOfWork: UnitOfWork,
    private val ids: IdGenerator,
    private val clock: Clock,
) : PointsUseCase {

    override suspend fun givePointsToPartner(amount: Int, reason: String) {
        val session = paired.require()
        val transaction = PointTransaction(
            id = ids.newId(),
            ownerId = session.me.id,
            petId = session.partner.id,
            amount = Rules.signedAmount(amount),
            reason = Rules.reason(reason),
            kind = TransactionKind.GIFT,
            createdAt = clock.now(),
        )
        unitOfWork.run { recordTransaction(session.couple.id, transaction) }
    }

    override fun observeHistory(limit: Int): Flow<List<PointTransaction>> =
        paired.observe(whenNotPaired = emptyList()) { ledger.observeHistory(it.couple.id, limit) }
}
