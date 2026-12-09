package io.github.hvtklab.heroai.server.service

import io.github.hvtklab.heroai.contract.ContractJson
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.bridge.event.BattleEndedEvent
import io.github.hvtklab.heroai.contract.bridge.event.BridgeEventBatchRequest
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.PlayerDecisionEvent
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory
import io.github.hvtklab.heroai.server.domain.memory.MemorySource
import io.github.hvtklab.heroai.server.domain.memory.ParticipantRole
import io.github.hvtklab.heroai.server.domain.social.BattleBondProcessor
import io.github.hvtklab.heroai.server.domain.social.DailySocialProcessor
import io.github.hvtklab.heroai.server.domain.social.GameRelationState
import io.github.hvtklab.heroai.server.domain.social.ModCompatibilityState
import io.github.hvtklab.heroai.server.domain.social.MonthlyDecayProcessor
import io.github.hvtklab.heroai.server.domain.social.SocialPairState
import io.github.hvtklab.heroai.server.infra.database.dao.CampaignDao
import io.github.hvtklab.heroai.server.infra.database.dao.MemoryDao
import io.github.hvtklab.heroai.server.infra.database.dao.PendingCommandDao
import io.github.hvtklab.heroai.server.infra.database.dao.SocialPairDao
import io.github.hvtklab.heroai.server.infra.database.entity.CampaignEntity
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
    private val dailySocialProcessor: DailySocialProcessor,
    private val monthlyDecayProcessor: MonthlyDecayProcessor,
    private val transactionRunner: TransactionRunner,
) {
    suspend fun ingest(request: BridgeEventBatchRequest): EventIngestionResult =
        transactionRunner.inTransaction {
            var campaign = campaignDao.findByKey(request.campaignKey.value)
                ?: return@inTransaction EventIngestionResult.UnknownCampaign

            val playerHeroId = HeroId(campaign.playerId)
            var queuedInBatch = 0

            for (event in request.events) {
                when (event) {
                    is BattleEndedEvent -> {
                        queuedInBatch += handleBattleEnded(request.campaignKey.value, playerHeroId, event)
                    }

                    is DayTickEvent -> {
                        val (updatedCampaign, queued) = handleDayTick(campaign, playerHeroId, event)
                        campaign = updatedCampaign
                        queuedInBatch += queued
                    }

                    is PlayerDecisionEvent -> {
                        // Processed in HVTK-5b-2
                    }
                }
            }

            EventIngestionResult.Accepted(
                processedEvents = request.events.size,
                queuedCommands = queuedInBatch,
            )
        }

    private suspend fun handleBattleEnded(
        campaignKey: String,
        playerHeroId: HeroId,
        event: BattleEndedEvent,
    ): Int {
        val result = battleBondProcessor.process(
            event = event,
            playerHeroId = playerHeroId,
        )
        val gameDay = event.date.gameDay

        val content = result.memoryContent
        if (content != null) {
            insertMemory(
                campaignKey = campaignKey,
                gameDay = gameDay,
                source = MemorySource.GAME_NATIVE,
                category = MemoryCategory.BATTLE,
                cityId = event.cityId?.value,
                content = content,
                participantIds = result.participantIds,
                primaryCandidate = playerHeroId,
            )
        }

        for ((pair, delta) in result.pairDeltas) {
            val existing = socialPairDao.findActivePair(
                campaignKey = campaignKey,
                heroAId = pair.heroA.value,
                heroBId = pair.heroB.value,
            )
            socialPairDao.upsert(
                SocialPairEntity(
                    campaignKey = campaignKey,
                    heroAId = pair.heroA.value,
                    heroBId = pair.heroB.value,
                    gameDay = gameDay,
                    affinityScore = (existing?.affinityScore ?: 0) + delta,
                    battleCompat = ((existing?.battleCompat ?: 0) + result.dynamicCompatDelta)
                        .coerceAtMost(MAX_BATTLE_COMPAT),
                    socialCompat = existing?.socialCompat ?: 0,
                    relationType = existing?.relationType ?: HeroRelationType.STRANGER,
                    lastInteractionDay = gameDay,
                    isReverted = false,
                ),
            )
        }

        return enqueueCommands(campaignKey, gameDay, result.commands)
    }

    private suspend fun handleDayTick(
        campaign: CampaignEntity,
        playerHeroId: HeroId,
        event: DayTickEvent,
    ): Pair<CampaignEntity, Int> {
        val gameDay = event.date.gameDay
        val currentMonthIndex = event.date.year * 12 + event.date.month
        var nextSocialGameDay = campaign.lastSocialGameDay
        var nextDecayMonthIndex = campaign.lastDecayMonthIndex
        var queued = 0

        if (dailySocialProcessor.shouldRun(gameDay, nextSocialGameDay)) {
            val pairEntities = socialPairDao.findActiveByCampaign(campaign.campaignKey)
            val pairMap = pairEntities.associate { entity ->
                val pair = HeroPair(HeroId(entity.heroAId), HeroId(entity.heroBId))
                pair to entity.toState(pair)
            }
            val outcomes = dailySocialProcessor.process(
                event = event,
                existingPairs = pairMap,
                playerHeroId = playerHeroId,
            )
            for (outcome in outcomes) {
                val existing = socialPairDao.findActivePair(
                    campaignKey = campaign.campaignKey,
                    heroAId = outcome.pair.heroA.value,
                    heroBId = outcome.pair.heroB.value,
                )
                socialPairDao.upsert(
                    SocialPairEntity(
                        campaignKey = campaign.campaignKey,
                        heroAId = outcome.pair.heroA.value,
                        heroBId = outcome.pair.heroB.value,
                        gameDay = gameDay,
                        affinityScore = outcome.newAffinityScore,
                        battleCompat = existing?.battleCompat ?: 0,
                        socialCompat = outcome.newSocialCompat,
                        relationType = existing?.relationType ?: HeroRelationType.STRANGER,
                        lastInteractionDay = gameDay,
                        isReverted = false,
                    ),
                )
                insertMemory(
                    campaignKey = campaign.campaignKey,
                    gameDay = gameDay,
                    source = MemorySource.MOD_SIMULATION,
                    category = outcome.memoryCategory,
                    cityId = outcome.cityId?.value,
                    content = outcome.memoryContent,
                    participantIds = outcome.pair.toList(),
                    primaryCandidate = playerHeroId,
                )
                queued += enqueueCommands(campaign.campaignKey, gameDay, outcome.commands)
            }
            nextSocialGameDay = gameDay
        }

        if (currentMonthIndex > nextDecayMonthIndex) {
            val pairEntities = socialPairDao.findActiveByCampaign(campaign.campaignKey)
            val entityByPair = pairEntities.associateBy {
                HeroPair(HeroId(it.heroAId), HeroId(it.heroBId))
            }
            val pairStates = entityByPair.map { (pair, entity) -> entity.toState(pair) }
            val decays = monthlyDecayProcessor.process(
                currentGameDay = gameDay,
                pairs = pairStates,
            )
            val decayCommands = mutableListOf<ServerCommand>()
            for (decay in decays) {
                val existing = entityByPair.getValue(decay.pair)
                socialPairDao.upsert(
                    existing.copy(
                        gameDay = gameDay,
                        affinityScore = decay.newAffinityScore,
                        isReverted = false,
                    ),
                )
                decayCommands += decay.command
            }
            queued += enqueueCommands(campaign.campaignKey, gameDay, decayCommands)
            nextDecayMonthIndex = currentMonthIndex
        }

        val updatedCampaign = if (
            nextSocialGameDay != campaign.lastSocialGameDay ||
            nextDecayMonthIndex != campaign.lastDecayMonthIndex
        ) {
            val saved = campaign.copy(
                lastSocialGameDay = nextSocialGameDay,
                lastDecayMonthIndex = nextDecayMonthIndex,
            )
            campaignDao.upsert(saved)
            saved
        } else {
            campaign
        }

        return updatedCampaign to queued
    }

    private suspend fun insertMemory(
        campaignKey: String,
        gameDay: Int,
        source: MemorySource,
        category: MemoryCategory,
        cityId: String?,
        content: String,
        participantIds: List<HeroId>,
        primaryCandidate: HeroId,
    ) {
        val memoryId = memoryDao.insert(
            MemoryEntity(
                campaignKey = campaignKey,
                gameDay = gameDay,
                source = source,
                category = category,
                cityId = cityId,
                content = content,
            ),
        )
        val hasPrimary = primaryCandidate in participantIds
        val participants = participantIds.mapIndexed { index, heroId ->
            val isPrimary = if (hasPrimary) heroId == primaryCandidate else index == 0
            MemoryParticipantEntity(
                memoryId = memoryId,
                heroId = heroId.value,
                role = if (isPrimary) ParticipantRole.PRIMARY else ParticipantRole.PARTICIPANT,
            )
        }
        memoryDao.insertParticipants(participants)
    }

    private suspend fun enqueueCommands(
        campaignKey: String,
        gameDay: Int,
        commands: List<ServerCommand>,
    ): Int {
        if (commands.isEmpty()) return 0
        pendingCommandDao.insertAll(
            commands.map { command ->
                PendingCommandEntity(
                    commandId = command.commandId.value,
                    campaignKey = campaignKey,
                    gameDay = gameDay,
                    payloadJson = ContractJson.encodeToString<ServerCommand>(command),
                )
            },
        )
        return commands.size
    }

    private fun SocialPairEntity.toState(pair: HeroPair): SocialPairState = SocialPairState(
        pair = pair,
        gameRelation = GameRelationState(
            estimatedPoints = affinityScore,
            relationType = relationType,
        ),
        modCompat = ModCompatibilityState(
            battleCompat = battleCompat,
            socialCompat = socialCompat,
        ),
        lastInteractionDay = lastInteractionDay,
    )

    companion object {
        private const val MAX_BATTLE_COMPAT = 15
    }
}
