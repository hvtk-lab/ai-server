package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommandAckRequest
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommandBatchResponse
import io.github.hvtklab.heroai.contract.bridge.event.BattleEndedEvent
import io.github.hvtklab.heroai.contract.bridge.event.BridgeEventBatchRequest
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.PlayerDecisionEvent
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory
import io.github.hvtklab.heroai.server.domain.memory.MemorySource
import io.github.hvtklab.heroai.server.domain.memory.ParticipantRole
import io.github.hvtklab.heroai.server.domain.social.BattleBondProcessor
import io.github.hvtklab.heroai.server.infra.database.dao.CampaignDao
import io.github.hvtklab.heroai.server.infra.database.dao.MemoryDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingCommandDao
import io.github.hvtklab.heroai.server.infra.database.dao.SocialPairDao
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryEntity
import io.github.hvtklab.heroai.server.infra.database.entity.MemoryParticipantEntity
import io.github.hvtklab.heroai.server.infra.database.entity.PendingCommandEntity
import io.github.hvtklab.heroai.server.infra.database.entity.SocialPairEntity

class EventIngestionService(
    private val campaignDao: CampaignDao,
    private val memoryDao: MemoryDao,
    private val socialPairDao: SocialPairDao,
    private val pendingCommandDao: PendingCommandDao,
    private val battleBondProcessor: BattleBondProcessor,
    private val transactionRunner: TransactionRunner,
) {
    suspend fun ingest(request: BridgeEventBatchRequest): EventIngestionResult =
        transactionRunner.inTransaction {
            val campaign = campaignDao.findByKey(request.campaignKey.value)
                ?: return@inTransaction EventIngestionResult.UnknownCampaign

            val playerHeroId = HeroId(campaign.playerId)
            var queuedInBatch = 0

            for (event in request.events) {
                when (event) {
                    is BattleEndedEvent -> {
                        val result = battleBondProcessor.process(
                            event = event,
                            playerHeroId = playerHeroId,
                        )
                        val gameDay = event.date.gameDay

                        val content = result.memoryContent
                        if (content != null) {
                            val memoryId = memoryDao.insert(
                                MemoryEntity(
                                    campaignKey = request.campaignKey.value,
                                    gameDay = gameDay,
                                    source = MemorySource.GAME_NATIVE,
                                    category = MemoryCategory.BATTLE,
                                    cityId = event.cityId?.value,
                                    content = content,
                                ),
                            )
                            val hasPlayer = playerHeroId in result.participantIds
                            val participants = result.participantIds.mapIndexed { index, heroId ->
                                val isPrimary = if (hasPlayer) heroId == playerHeroId else index == 0
                                MemoryParticipantEntity(
                                    memoryId = memoryId,
                                    heroId = heroId.value,
                                    role = if (isPrimary) {
                                        ParticipantRole.PRIMARY
                                    } else {
                                        ParticipantRole.PARTICIPANT
                                    },
                                )
                            }
                            memoryDao.insertParticipants(participants)
                        }

                        for ((pair, delta) in result.pairDeltas) {
                            val existing = socialPairDao.findActivePair(
                                campaignKey = request.campaignKey.value,
                                heroAId = pair.heroA.value,
                                heroBId = pair.heroB.value,
                            )
                            socialPairDao.upsert(
                                SocialPairEntity(
                                    campaignKey = request.campaignKey.value,
                                    heroAId = pair.heroA.value,
                                    heroBId = pair.heroB.value,
                                    affinityScore = (existing?.affinityScore ?: 0) + delta,
                                    battleCompat = ((existing?.battleCompat ?: 0) + result.dynamicCompatDelta)
                                        .coerceAtMost(MAX_BATTLE_COMPAT),
                                    socialCompat = existing?.socialCompat ?: 0,
                                    relationType = existing?.relationType
                                        ?: io.github.hvtklab.heroai.contract.common.HeroRelationType.STRANGER,
                                    lastInteractionDay = gameDay,
                                    isReverted = false,
                                ),
                            )
                        }

                        if (result.commands.isNotEmpty()) {
                            pendingCommandDao.insertAll(
                                result.commands.map { command ->
                                    PendingCommandEntity(
                                        commandId = command.commandId.value,
                                        campaignKey = request.campaignKey.value,
                                        gameDay = gameDay,
                                        payloadJson = ContractJson.encodeToString<ServerCommand>(command),
                                    )
                                },
                            )
                            queuedInBatch += result.commands.size
                        }
                    }

                    is DayTickEvent, is PlayerDecisionEvent -> {
                        // Processed in HVTK-5b
                    }
                }
            }

            EventIngestionResult.Accepted(
                processedEvents = request.events.size,
                queuedCommands = queuedInBatch,
            )
        }

    companion object {
        private const val MAX_BATTLE_COMPAT = 15
    }
}
