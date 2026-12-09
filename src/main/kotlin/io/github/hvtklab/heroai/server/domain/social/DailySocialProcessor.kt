package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.NotificationImportance
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.i18n.HeroParam
import io.github.hvtklab.heroai.contract.common.i18n.LocalizedText
import io.github.hvtklab.heroai.contract.common.i18n.TextParam
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class DailySocialProcessor(
    private val random: Random = Random.Default,
    private val intervalDays: Int = DEFAULT_INTERVAL_DAYS,
    private val interactionsPerHeroPerYear: Int = DEFAULT_INTERACTIONS_PER_HERO_PER_YEAR,
    private val nextCommandId: () -> CommandId = { CommandId("cmd-${Uuid.generateV7()}") },
) {
    fun shouldRun(
        currentGameDay: Int,
        lastSocialGameDay: Int,
    ): Boolean = currentGameDay > lastSocialGameDay && (currentGameDay - lastSocialGameDay) >= intervalDays

    fun computePairQuota(eligibleHeroCount: Int): Int {
        if (eligibleHeroCount < 2) return 0
        val stepsPerYear = DAYS_PER_YEAR / intervalDays.coerceAtLeast(1)
        val raw = ((eligibleHeroCount * interactionsPerHeroPerYear) / (2.0 * stepsPerYear)).roundToInt()
        return raw.coerceIn(1, eligibleHeroCount / 2)
    }

    fun computeCandidateWeight(
        points: Int,
        totalCompat: Int,
        isCourting: Boolean,
        sameCity: Boolean,
        sameFaction: Boolean,
    ): Double {
        val effectiveCompat = when {
            points == 0 && !isCourting -> 0.0
            points < 300 && !isCourting -> totalCompat * (0.15 + random.nextDouble() * 0.30)
            points < 600 && !isCourting -> totalCompat * (0.50 + random.nextDouble() * 0.30)
            else -> totalCompat.toDouble()
        }
        val baseWeight = maxOf(0.1, 1.0 + (points / 200.0) + (effectiveCompat / 20.0))
        val cityFactor = if (sameCity) SAME_CITY_WEIGHT_MULTIPLIER else 1.0
        val factionFactor = if (sameFaction) SAME_FACTION_WEIGHT_MULTIPLIER else 1.0
        return baseWeight * cityFactor * factionFactor
    }

    fun process(
        event: DayTickEvent,
        existingPairs: Map<HeroPair, SocialPairState>,
        playerHeroId: HeroId? = null,
    ): List<SocialInteractionOutcome> {
        val byProvince = event.heroes
            .filter { it.provinceId != null }
            .groupBy { it.provinceId!! }
            .filterValues { it.size >= 2 }

        if (byProvince.isEmpty()) return emptyList()

        val inviters = byProvince.values.flatten().toMutableList()
        val pairQuota = computePairQuota(inviters.size)
        if (pairQuota <= 0) return emptyList()

        val busyThisTick = hashSetOf<HeroId>()
        val outcomes = mutableListOf<SocialInteractionOutcome>()
        val workingPairs = existingPairs.toMutableMap()

        for (idx in inviters.indices) {
            if (outcomes.size >= pairQuota) break

            val swapIdx = idx + random.nextInt(inviters.size - idx)
            val heroA = inviters[swapIdx]
            inviters[swapIdx] = inviters[idx]
            inviters[idx] = heroA

            if (heroA.heroId in busyThisTick) continue

            val provincePeers = byProvince[heroA.provinceId] ?: continue
            val candidates = buildCandidates(heroA, provincePeers, busyThisTick, workingPairs)
            if (candidates.isEmpty()) continue

            val chosen = pickWeightedCandidate(candidates)
            val heroB = chosen.peer
            busyThisTick += heroA.heroId
            busyThisTick += heroB.heroId

            val pair = HeroPair.of(heroA.heroId, heroB.heroId)
            val state = chosen.state ?: SocialPairState(pair = pair)
            val outcome = resolveInteraction(heroA, heroB, state, chosen.points, chosen.totalCompat, playerHeroId)
            outcomes += outcome

            workingPairs[pair] = state.copy(
                affinityScore = outcome.newAffinityScore,
                socialCompat = outcome.newSocialCompat,
                lastInteractionDay = event.date.gameDay,
            )
        }

        return outcomes
    }

    private fun buildCandidates(
        heroA: HeroSnapshot,
        provincePeers: List<HeroSnapshot>,
        busyThisTick: Set<HeroId>,
        pairs: Map<HeroPair, SocialPairState>,
    ): List<WeightedCandidate> {
        val candidates = mutableListOf<WeightedCandidate>()
        for (heroB in provincePeers) {
            if (heroB.heroId == heroA.heroId || heroB.heroId in busyThisTick) continue

            val pair = HeroPair.of(heroA.heroId, heroB.heroId)
            val state = pairs[pair]
            val relationType = state?.relationType ?: HeroRelationType.STRANGER
            if (relationType in protectedRelations) continue

            val baseCompat = CompatibilityCalculator.evaluate(heroA, heroB).score
            val totalCompat = baseCompat + (state?.totalDynamicCompat() ?: 0)
            val points = maxOf(state?.affinityScore ?: 0, 0)
            val isCourting = relationType == HeroRelationType.LOVER
            val sameCity = heroA.cityId != null && heroA.cityId == heroB.cityId
            val sameFaction = heroA.factionId != null && heroA.factionId == heroB.factionId
            val weight = computeCandidateWeight(
                points = points,
                totalCompat = totalCompat,
                isCourting = isCourting,
                sameCity = sameCity,
                sameFaction = sameFaction,
            )

            candidates += WeightedCandidate(heroB, state, points, totalCompat, weight)
        }
        return candidates
    }

    private fun pickWeightedCandidate(candidates: List<WeightedCandidate>): WeightedCandidate {
        val totalWeight = candidates.sumOf { it.weight }
        var roll = random.nextDouble() * totalWeight
        for (candidate in candidates) {
            roll -= candidate.weight
            if (roll <= 0.0) return candidate
        }
        return candidates.last()
    }

    private fun resolveInteraction(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        state: SocialPairState,
        points: Int,
        totalCompat: Int,
        playerHeroId: HeroId?,
    ): SocialInteractionOutcome {
        val argueChance = if (totalCompat <= ARGUE_COMPAT_THRESHOLD) {
            ((-totalCompat - 4) * 2 - points / 50).coerceIn(0, MAX_ARGUE_CHANCE_PERCENT)
        } else {
            0
        }

        val involvesPlayer = playerHeroId != null && (heroA.heroId == playerHeroId || heroB.heroId == playerHeroId)
        val partner = if (heroA.heroId == playerHeroId) heroB else heroA

        if (argueChance > 0 && random.nextInt(100) < argueChance) {
            val newAffinity = (points + ARGUE_FAVOR_DELTA).coerceAtLeast(0)
            val newSocialCompat = (state.socialCompat + ARGUE_SOCIAL_COMPAT_DELTA).coerceAtLeast(MIN_SOCIAL_COMPAT)
            val commands = mutableListOf<ServerCommand>(
                AdjustRelationMetricsCommand(
                    commandId = nextCommandId(),
                    pair = state.pair,
                    favorDelta = ARGUE_FAVOR_DELTA,
                ),
            )
            if (involvesPlayer) {
                commands += ShowNotificationCommand(
                    commandId = nextCommandId(),
                    title = LocalizedText(
                        templateKey = "social.conflict.title",
                        fallbackText = "Disagreement",
                    ),
                    message = LocalizedText(
                        templateKey = "social.conflict.body",
                        params = mapOf(
                            "hero" to HeroParam(partner.heroId, partner.name),
                            "delta" to TextParam(ARGUE_FAVOR_DELTA.toString()),
                        ),
                        fallbackText = "${partner.name} visited and had a disagreement ($ARGUE_FAVOR_DELTA).",
                    ),
                    importance = NotificationImportance.LOW,
                    subjectHeroId = partner.heroId,
                )
            }

            return SocialInteractionOutcome(
                pair = state.pair,
                participantIds = listOf(heroA.heroId, heroB.heroId),
                kind = SocialInteractionKind.CONFLICT,
                favorDelta = ARGUE_FAVOR_DELTA,
                newAffinityScore = newAffinity,
                newSocialCompat = newSocialCompat,
                memoryCategory = MemoryCategory.CONFLICT,
                memoryContent = "${heroA.name} and ${heroB.name} disagreed during a social visit ($ARGUE_FAVOR_DELTA).",
                cityId = heroA.cityId ?: heroB.cityId,
                commands = commands,
            )
        }

        var gain = random.nextInt(MIN_BASE_HARMONY_GAIN, MAX_BASE_HARMONY_GAIN_EXCLUSIVE) +
            (totalCompat / 4).coerceIn(-10, 15)
        if (state.relationType == HeroRelationType.LOVER) {
            gain = (gain * COURTING_GAIN_MULTIPLIER).roundToInt()
        }
        gain = maxOf(MIN_FINAL_HARMONY_GAIN, gain)

        val cap = if (state.relationType == HeroRelationType.LOVER) LOVER_AFFINITY_CAP else FRIEND_AFFINITY_CAP
        val newAffinity = minOf(cap, points + gain)
        val newSocialCompat = if (totalCompat >= 0) {
            minOf(MAX_SOCIAL_COMPAT, state.socialCompat + HARMONY_SOCIAL_COMPAT_DELTA)
        } else {
            state.socialCompat
        }

        val commands = mutableListOf<ServerCommand>(
            AdjustRelationMetricsCommand(
                commandId = nextCommandId(),
                pair = state.pair,
                favorDelta = gain,
            ),
        )
        if (involvesPlayer) {
            commands += ShowNotificationCommand(
                commandId = nextCommandId(),
                title = LocalizedText(
                    templateKey = "social.harmony.title",
                    fallbackText = "Friendly Visit",
                ),
                message = LocalizedText(
                    templateKey = "social.harmony.body",
                    params = mapOf(
                        "hero" to HeroParam(partner.heroId, partner.name),
                        "delta" to TextParam("+$gain"),
                    ),
                    fallbackText = "${partner.name} visited and grew closer (+$gain).",
                ),
                importance = NotificationImportance.DEFAULT,
                subjectHeroId = partner.heroId,
            )
        }

        return SocialInteractionOutcome(
            pair = state.pair,
            participantIds = listOf(heroA.heroId, heroB.heroId),
            kind = SocialInteractionKind.HARMONY,
            favorDelta = gain,
            newAffinityScore = newAffinity,
            newSocialCompat = newSocialCompat,
            memoryCategory = MemoryCategory.SOCIAL,
            memoryContent = "${heroA.name} and ${heroB.name} socialized harmoniously (+$gain).",
            cityId = heroA.cityId ?: heroB.cityId,
            commands = commands,
        )
    }

    private data class WeightedCandidate(
        val peer: HeroSnapshot,
        val state: SocialPairState?,
        val points: Int,
        val totalCompat: Int,
        val weight: Double,
    )

    companion object {
        const val DEFAULT_INTERVAL_DAYS = 7
        const val DEFAULT_INTERACTIONS_PER_HERO_PER_YEAR = 12
        const val DAYS_PER_YEAR = 360.0
        const val SAME_CITY_WEIGHT_MULTIPLIER = 1.5
        const val SAME_FACTION_WEIGHT_MULTIPLIER = 1.35

        const val ARGUE_COMPAT_THRESHOLD = -5
        const val MAX_ARGUE_CHANCE_PERCENT = 40
        const val ARGUE_FAVOR_DELTA = -15
        const val ARGUE_SOCIAL_COMPAT_DELTA = -2
        const val MIN_SOCIAL_COMPAT = -10

        const val MIN_BASE_HARMONY_GAIN = 15
        const val MAX_BASE_HARMONY_GAIN_EXCLUSIVE = 36
        const val COURTING_GAIN_MULTIPLIER = 1.35
        const val MIN_FINAL_HARMONY_GAIN = 6
        const val HARMONY_SOCIAL_COMPAT_DELTA = 1
        const val MAX_SOCIAL_COMPAT = 6
        const val FRIEND_AFFINITY_CAP = 1400
        const val LOVER_AFFINITY_CAP = 1800

        private val protectedRelations: Set<HeroRelationType> = setOf(
            HeroRelationType.SWORN_SIBLING,
            HeroRelationType.SPOUSE,
            HeroRelationType.PARENT,
            HeroRelationType.CHILD,
            HeroRelationType.SIBLING,
        )
    }
}
