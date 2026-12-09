package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.NotificationImportance
import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.RelationMetricDeltas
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

    fun computeArgueChance(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        state: SocialPairState,
        totalCompat: Int,
    ): Int {
        val base = baseArgueChance(totalCompat)
        val relationMod = relationArgueModifier(state.relationType, maxOf(state.affinityScore, 0))
        val traitMod = traitArgueModifier(heroA) + traitArgueModifier(heroB)
        return (base + relationMod + traitMod).coerceIn(MIN_ARGUE_CHANCE_PERCENT, MAX_ARGUE_CHANCE_PERCENT)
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

        val eligibleHeroes = byProvince.values.flatten().toMutableList()
        val pairQuota = computePairQuota(eligibleHeroes.size)
        if (pairQuota <= 0) return emptyList()

        val busyThisTick = hashSetOf<HeroId>()
        val outcomes = mutableListOf<SocialInteractionOutcome>()

        for (idx in eligibleHeroes.indices) {
            if (outcomes.size >= pairQuota) break

            val swapIdx = idx + random.nextInt(eligibleHeroes.size - idx)
            val heroA = eligibleHeroes[swapIdx]
            eligibleHeroes[swapIdx] = eligibleHeroes[idx]
            eligibleHeroes[idx] = heroA

            if (heroA.heroId in busyThisTick) continue

            val provincePeers = byProvince[heroA.provinceId] ?: continue
            val choices = buildPeerChoices(heroA, provincePeers, busyThisTick, existingPairs)
            if (choices.isEmpty()) continue

            val heroB = pickWeighted(choices)
            busyThisTick += heroA.heroId
            busyThisTick += heroB.heroId

            val pair = HeroPair.of(heroA.heroId, heroB.heroId)
            val state = existingPairs[pair] ?: SocialPairState(pair = pair)
            val compatibility = PairCompatibility(
                base = CompatibilityCalculator.evaluate(heroA, heroB),
                dynamic = state.modCompat,
            )

            outcomes += resolveInteraction(
                heroA = heroA,
                heroB = heroB,
                state = state,
                compatibility = compatibility,
                playerHeroId = playerHeroId,
            )
        }

        return outcomes
    }

    private fun buildPeerChoices(
        heroA: HeroSnapshot,
        provincePeers: List<HeroSnapshot>,
        busyThisTick: Set<HeroId>,
        existingPairs: Map<HeroPair, SocialPairState>,
    ): List<WeightedChoice<HeroSnapshot>> {
        val choices = mutableListOf<WeightedChoice<HeroSnapshot>>()
        for (heroB in provincePeers) {
            if (heroB.heroId == heroA.heroId || heroB.heroId in busyThisTick) continue

            val pair = HeroPair.of(heroA.heroId, heroB.heroId)
            val state = existingPairs[pair]
            val relationType = state?.relationType ?: HeroRelationType.STRANGER
            val compatibility = PairCompatibility(
                base = CompatibilityCalculator.evaluate(heroA, heroB),
                dynamic = state?.modCompat ?: ModCompatibilityState(),
            )
            val points = maxOf(state?.affinityScore ?: 0, 0)
            val weight = computeCandidateWeight(
                points = points,
                totalCompat = compatibility.total,
                isCourting = relationType == HeroRelationType.LOVER,
                sameCity = heroA.cityId != null && heroA.cityId == heroB.cityId,
                sameFaction = heroA.factionId != null && heroA.factionId == heroB.factionId,
            )

            choices += WeightedChoice(value = heroB, weight = weight)
        }
        return choices
    }

    private fun <T> pickWeighted(choices: List<WeightedChoice<T>>): T {
        val totalWeight = choices.sumOf { it.weight }
        var roll = random.nextDouble() * totalWeight
        for (choice in choices) {
            roll -= choice.weight
            if (roll <= 0.0) return choice.value
        }
        return choices.last().value
    }

    private fun resolveInteraction(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        state: SocialPairState,
        compatibility: PairCompatibility,
        playerHeroId: HeroId?,
    ): SocialInteractionOutcome {
        val argueChance = computeArgueChance(heroA, heroB, state, compatibility.total)
        val involvesPlayer = playerHeroId != null && (heroA.heroId == playerHeroId || heroB.heroId == playerHeroId)
        val partner = if (heroA.heroId == playerHeroId) heroB else heroA

        return if (random.nextInt(100) < argueChance) {
            buildConflictOutcome(heroA, heroB, state, involvesPlayer, partner)
        } else {
            buildHarmonyOutcome(heroA, heroB, state, compatibility.total, involvesPlayer, partner)
        }
    }

    private fun buildConflictOutcome(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        state: SocialPairState,
        involvesPlayer: Boolean,
        partner: HeroSnapshot,
    ): SocialInteractionOutcome {
        val points = maxOf(state.affinityScore, 0)
        val newAffinity = (points + ARGUE_FAVOR_DELTA).coerceAtLeast(0)
        val newSocialCompat = (state.modCompat.socialCompat + ARGUE_SOCIAL_COMPAT_DELTA)
            .coerceAtLeast(MIN_SOCIAL_COMPAT)

        val commands = mutableListOf<ServerCommand>(
            AdjustRelationMetricsCommand(
                commandId = nextCommandId(),
                pair = state.pair,
                deltas = RelationMetricDeltas(favor = ARGUE_FAVOR_DELTA),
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

    private fun buildHarmonyOutcome(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        state: SocialPairState,
        totalCompat: Int,
        involvesPlayer: Boolean,
        partner: HeroSnapshot,
    ): SocialInteractionOutcome {
        val points = maxOf(state.affinityScore, 0)
        var gain = random.nextInt(MIN_BASE_HARMONY_GAIN, MAX_BASE_HARMONY_GAIN_EXCLUSIVE) +
            (totalCompat / 4).coerceIn(-10, 15)
        if (state.relationType == HeroRelationType.LOVER) {
            gain = (gain * COURTING_GAIN_MULTIPLIER).roundToInt()
        }
        gain = maxOf(MIN_FINAL_HARMONY_GAIN, gain)

        val cap = if (state.relationType in closeBondRelations) CLOSE_BOND_AFFINITY_CAP else FRIEND_AFFINITY_CAP
        val newAffinity = minOf(cap, points + gain)
        val newSocialCompat = if (totalCompat >= 0) {
            minOf(MAX_SOCIAL_COMPAT, state.modCompat.socialCompat + HARMONY_SOCIAL_COMPAT_DELTA)
        } else {
            state.modCompat.socialCompat
        }

        val commands = mutableListOf<ServerCommand>(
            AdjustRelationMetricsCommand(
                commandId = nextCommandId(),
                pair = state.pair,
                deltas = RelationMetricDeltas(favor = gain),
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

    private fun baseArgueChance(totalCompat: Int): Int = when {
        totalCompat >= 25 -> 5
        totalCompat >= 10 -> 8
        totalCompat >= -4 -> 12
        else -> 16 + (-totalCompat - 5) * 2
    }

    private fun relationArgueModifier(relationType: HeroRelationType, points: Int): Int = when (relationType) {
        HeroRelationType.SWORN_SIBLING,
        HeroRelationType.SPOUSE,
        HeroRelationType.PARENT,
        HeroRelationType.CHILD,
        HeroRelationType.SIBLING,
        -> -3

        HeroRelationType.LOVER,
        HeroRelationType.CLOSE_FRIEND,
        HeroRelationType.FRIEND,
        -> -(points / 250)

        HeroRelationType.RIVAL -> 15
        HeroRelationType.ACQUAINTANCE,
        HeroRelationType.STRANGER,
        -> 0
    }

    private fun traitArgueModifier(hero: HeroSnapshot): Int {
        val normalized = hero.traits.map { it.trim().lowercase() }
        var mod = 0
        if (normalized.any { it in hotTemperedTraits }) mod += HOT_TEMPERED_ARGUE_MODIFIER
        if (normalized.any { it in calmTraits }) mod += CALM_ARGUE_MODIFIER
        return mod
    }

    companion object {
        const val DEFAULT_INTERVAL_DAYS = 7
        const val DEFAULT_INTERACTIONS_PER_HERO_PER_YEAR = 12
        const val DAYS_PER_YEAR = 360.0
        const val SAME_CITY_WEIGHT_MULTIPLIER = 1.5
        const val SAME_FACTION_WEIGHT_MULTIPLIER = 1.35

        const val MIN_ARGUE_CHANCE_PERCENT = 5
        const val MAX_ARGUE_CHANCE_PERCENT = 50
        const val HOT_TEMPERED_ARGUE_MODIFIER = 4
        const val CALM_ARGUE_MODIFIER = -2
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
        const val CLOSE_BOND_AFFINITY_CAP = 1800

        private val closeBondRelations: Set<HeroRelationType> = setOf(
            HeroRelationType.LOVER,
            HeroRelationType.SWORN_SIBLING,
            HeroRelationType.SPOUSE,
            HeroRelationType.PARENT,
            HeroRelationType.CHILD,
            HeroRelationType.SIBLING,
        )

        private val hotTemperedTraits: Set<String> = setOf(
            "proud",
            "hottempered",
            "arrogant",
            "reckless",
        )

        private val calmTraits: Set<String> = setOf(
            "calm",
            "humble",
            "gentle",
            "wise",
        )
    }
}
