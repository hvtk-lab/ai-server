package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroRef
import io.github.hvtklab.heroai.contract.common.RelationMetrics
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.contract.dashboard.SocialEventDto
import io.github.hvtklab.heroai.contract.dashboard.SocialOverviewDto
import io.github.hvtklab.heroai.contract.dashboard.SocialRelationshipDto
import io.github.hvtklab.heroai.server.infra.database.dao.BridgeSessionDao
import io.github.hvtklab.heroai.server.infra.database.dao.MemoryDao
import io.github.hvtklab.heroai.server.infra.database.dao.RelationshipDao

class SocialOverviewService(
    private val sessionService: SessionService,
    private val bridgeSessionDao: BridgeSessionDao,
    private val relationshipDao: RelationshipDao,
    private val memoryDao: MemoryDao,
    private val transactionRunner: TransactionRunner,
) {
    suspend fun overview(): SocialOverviewDto = transactionRunner.inTransaction {
        val status = sessionService.getServerStatus()
        val key = status.activeCampaignKey?.value ?: return@inTransaction SocialOverviewDto(status)
        val names = bridgeSessionDao.active()?.takeIf { it.campaignKey == key }?.latestRosterJson
            ?.let { ContractJson.decodeFromString<Map<String, String>>(it) }.orEmpty()

        fun hero(id: String) = HeroRef(HeroId(id), names[id] ?: id)

        SocialOverviewDto(
            status = status,
            relationships = relationshipDao.findActiveByCampaign(key, limit = 50).map { row ->
                SocialRelationshipDto(
                    hero(row.heroAId),
                    hero(row.heroBId),
                    row.relationType,
                    RelationMetrics(row.favor, row.respect, row.gratitude, row.approval),
                )
            },
            recentEvents = memoryDao.findRecentSocial(key, limit = 50).map { row ->
                val day = row.gameDay - 1
                SocialEventDto(
                    row.id,
                    GameDate(day / 372, (day % 372) / 31 + 1, day % 31 + 1),
                    row.category.name,
                    row.content,
                )
            },
        )
    }
}
