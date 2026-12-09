package io.github.hvtklab.heroai.server.service

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncRequest
import io.github.hvtklab.heroai.contract.bridge.session.SessionSyncResponse
import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.common.id.ScenarioId
import io.github.hvtklab.heroai.contract.dashboard.ServerStatusDto
import io.github.hvtklab.heroai.server.domain.campaign.CampaignKeyHasher
import io.github.hvtklab.heroai.server.infra.database.HeroAiDatabase
import io.github.hvtklab.heroai.server.infra.database.entity.CampaignEntity
import java.util.concurrent.atomic.AtomicReference

class SessionService(
    private val database: HeroAiDatabase,
    private val serverVersion: String = "0.1.0",
) {
    private val activeCampaignKey = AtomicReference<CampaignKey?>(null)

    suspend fun syncSession(request: SessionSyncRequest): SessionSyncResponse {
        val key = CampaignKeyHasher.hash(request.campaign)
        val incomingDay = request.currentDate.gameDay
        var rewoundFromDay: Int? = null

        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                val campaignDao = database.campaignDao()
                val memoryDao = database.memoryDao()
                val existing = campaignDao.findByKey(key.value)

                if (existing != null && incomingDay < existing.lastSeenGameDay) {
                    rewoundFromDay = existing.lastSeenGameDay
                    memoryDao.markRevertedAfter(
                        campaignKey = key.value,
                        cutoffGameDay = incomingDay,
                    )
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
                    ),
                )
            }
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
        val campaign = database.campaignDao().findByKey(key.value)
            ?: return ServerStatusDto(online = true, activeCampaignKey = key)
        val activeMemories = database.memoryDao().countActiveByCampaign(key.value)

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
