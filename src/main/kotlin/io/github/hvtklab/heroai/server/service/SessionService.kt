package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncResponse
import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import io.github.hvtklab.heroai.contract.dashboard.ServerStatusDto
import io.github.hvtklab.heroai.server.domain.campaign.CampaignKeyHasher
import io.github.hvtklab.heroai.server.infra.database.dao.CampaignDao
import io.github.hvtklab.heroai.server.infra.database.dao.MemoryDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingChoiceDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingCommandDao
import io.github.hvtklab.heroai.server.infra.database.dao.RelationshipDao
import io.github.hvtklab.heroai.server.infra.database.entity.CampaignEntity
import java.util.concurrent.atomic.AtomicReference

class SessionService(
    private val campaignDao: CampaignDao,
    private val memoryDao: MemoryDao,
    private val relationshipDao: RelationshipDao,
    private val pendingCommandDao: PendingCommandDao,
    private val transactionRunner: TransactionRunner,
    private val serverVersion: String = "0.1.0",
    private val pendingChoiceDao: PendingChoiceDao? = null,
) {
    private val activeCampaignKey = AtomicReference<CampaignKey?>(null)

    /**
     * Registers or updates campaign timeline cursor, soft-reverting future state on save-load rewind.
     *
     * Complexity: Time `O(log M + log R + log Q + K_rev)` on rewind (indexed SQLite range updates across
     * `K_rev` future rows); `O(log C)` when advancing forward (`C` = campaigns).
     */
    suspend fun syncSession(request: SessionSyncRequest): SessionSyncResponse {
        val key = CampaignKeyHasher.hash(request.campaign)
        val incomingDay = request.currentDate.gameDay
        val incomingMonthIndex = request.currentDate.inWholeMonths
        var rewoundFromDay: Int? = null

        transactionRunner.inTransaction {
            val existing = campaignDao.findByKey(key.value)

            val isRewind = existing != null && incomingDay < existing.lastSeenGameDay
            if (isRewind) {
                rewoundFromDay = existing.lastSeenGameDay
                memoryDao.markRevertedAfter(
                    campaignKey = key.value,
                    cutoffGameDay = incomingDay,
                )
                relationshipDao.markRevertedAfter(
                    campaignKey = key.value,
                    cutoffGameDay = incomingDay,
                )
                pendingCommandDao.markRevertedAfter(
                    campaignKey = key.value,
                    cutoffGameDay = incomingDay,
                )
                pendingChoiceDao?.markRevertedAfter(
                    campaignKey = key.value,
                    cutoffGameDay = incomingDay,
                )
            }

            val nextSocialGameDay = when {
                existing == null -> incomingDay
                isRewind -> minOf(existing.lastSocialGameDay, incomingDay)
                else -> existing.lastSocialGameDay
            }
            val nextDecayMonthIndex = when {
                existing == null -> incomingMonthIndex
                isRewind -> minOf(existing.lastDecayMonthIndex, incomingMonthIndex)
                else -> existing.lastDecayMonthIndex
            }

            campaignDao.upsert(
                CampaignEntity(
                    campaignKey = key.value,
                    playerId = request.campaign.playerId.value,
                    scenarioId = request.campaign.scenarioId.value,
                    playerName = request.campaign.playerName,
                    birthYear = request.campaign.birthYear,
                    branchId = request.campaign.branchId,
                    lastSeenYear = request.currentDate.year,
                    lastSeenMonth = request.currentDate.month,
                    lastSeenDay = request.currentDate.day,
                    lastSeenGameDay = incomingDay,
                    lastSocialGameDay = nextSocialGameDay,
                    lastDecayMonthIndex = nextDecayMonthIndex,
                    historicalSeeded = if (isRewind) false else (existing?.historicalSeeded ?: false),
                ),
            )
        }

        activeCampaignKey.set(key)
        return SessionSyncResponse(
            campaignKey = key,
            rewoundFromDay = rewoundFromDay,
            serverVersion = serverVersion,
        )
    }

    suspend fun getServerStatus(): ServerStatusDto {
        val key = activeCampaignKey.get() ?: return ServerStatusDto(online = true)
        val campaign = campaignDao.findByKey(key.value)
            ?: return ServerStatusDto(online = true, activeCampaignKey = key)
        val activeMemories = memoryDao.countActiveByCampaign(key.value)

        return ServerStatusDto(
            online = true,
            activeCampaign = CampaignRef(
                playerId = HeroId(campaign.playerId),
                scenarioId = ScenarioId(campaign.scenarioId),
                playerName = campaign.playerName,
                birthYear = campaign.birthYear,
                branchId = campaign.branchId,
            ),
            activeCampaignKey = key,
            lastGameDate = GameDate(
                year = campaign.lastSeenYear,
                month = campaign.lastSeenMonth,
                day = campaign.lastSeenDay,
            ),
            activeMemoryCount = activeMemories,
        )
    }
}
