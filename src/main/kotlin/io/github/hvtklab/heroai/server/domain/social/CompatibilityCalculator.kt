package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import kotlin.math.abs

object CompatibilityCalculator {
    private val hobbyTraits: Set<String> = setOf(
        "likewine",
        "likeforce",
        "likewise",
        "likerule",
        "likebook",
        "likehorse",
        "likeweapon",
        "liketreasure",
        "curious",
        "appreciate",
    )

    fun evaluate(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        weights: CompatibilityWeights = CompatibilityWeights(),
    ): CompatibilityEvaluation {
        val reasons = mutableListOf<CompatibilityReason>()
        val profileA = OfficerProficiencyClassifier.classify(heroA)
        val profileB = OfficerProficiencyClassifier.classify(heroB)

        evaluateOfficerCompatibility(profileA, profileB, weights, reasons)
        evaluateTraits(heroA, heroB, profileA.tier, profileB.tier, weights, reasons)

        val factionA = heroA.factionId
        if (factionA != null && factionA == heroB.factionId) {
            reasons += CompatibilityReason(
                code = CompatibilityReasonCode.SAME_FACTION,
                delta = weights.sameFactionBonus,
                detail = factionA.value,
            )
        }

        val rawScore = reasons.sumOf { it.delta }
        return CompatibilityEvaluation(
            score = rawScore.coerceIn(weights.minScore, weights.maxScore),
            reasons = reasons,
        )
    }

    private fun evaluateOfficerCompatibility(
        profileA: OfficerProfile,
        profileB: OfficerProfile,
        weights: CompatibilityWeights,
        reasons: MutableList<CompatibilityReason>,
    ) {
        val tierDiff = abs(profileA.tier - profileB.tier)
        when {
            tierDiff <= 1 -> {
                val trackA = profileA.track
                val trackB = profileB.track
                when {
                    trackA.isComplementaryTo(trackB) -> {
                        reasons += CompatibilityReason(
                            code = CompatibilityReasonCode.COMPLEMENTARY_TRACK,
                            delta = weights.complementaryTrackBonus,
                            detail = "${trackA.name}:${trackB.name}",
                        )
                    }

                    trackA == trackB -> {
                        reasons += CompatibilityReason(
                            code = CompatibilityReasonCode.SAME_TRACK,
                            delta = weights.sameTrackBonus,
                            detail = trackA.name,
                        )
                    }

                    trackA.branch == trackB.branch -> {
                        reasons += CompatibilityReason(
                            code = CompatibilityReasonCode.SAME_BRANCH,
                            delta = weights.sameBranchBonus,
                            detail = trackA.branch.name,
                        )
                    }
                }
            }

            tierDiff == 2 -> {
                reasons += CompatibilityReason(
                    code = CompatibilityReasonCode.TIER_GAP_MODERATE,
                    delta = weights.tierDiffTwoPenalty,
                )
            }

            else -> {
                reasons += CompatibilityReason(
                    code = CompatibilityReasonCode.TIER_GAP_LARGE,
                    delta = weights.tierDiffThreePlusPenalty,
                )
            }
        }
    }

    private fun evaluateTraits(
        heroA: HeroSnapshot,
        heroB: HeroSnapshot,
        tierA: Int,
        tierB: Int,
        weights: CompatibilityWeights,
        reasons: MutableList<CompatibilityReason>,
    ) {
        val traitsA = heroA.traits.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val traitsB = heroB.traits.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        var hobbyBonusTotal = 0
        for (trait in traitsA) {
            if (trait !in hobbyTraits || trait !in traitsB) continue
            val remaining = (weights.sharedHobbyMaxBonus - hobbyBonusTotal).coerceAtLeast(0)
            val delta = minOf(weights.sharedHobbyBonus, remaining)
            if (delta > 0) {
                hobbyBonusTotal += delta
                reasons += CompatibilityReason(
                    code = CompatibilityReasonCode.SHARED_HOBBY,
                    delta = delta,
                    detail = trait,
                )
            }
        }

        if (("likewine" in traitsA && "hatewine" in traitsB) ||
            ("hatewine" in traitsA && "likewine" in traitsB)
        ) {
            reasons += CompatibilityReason(
                code = CompatibilityReasonCode.WINE_CLASH,
                delta = weights.wineClashPenalty,
            )
        }

        if ("proud" in traitsA && "proud" in traitsB) {
            reasons += CompatibilityReason(
                code = CompatibilityReasonCode.MUTUAL_PRIDE,
                delta = weights.bothProudPenalty,
            )
        }

        if (("jealous" in traitsA && tierB > tierA) ||
            ("jealous" in traitsB && tierA > tierB)
        ) {
            reasons += CompatibilityReason(
                code = CompatibilityReasonCode.JEALOUS_OF_HIGHER_TIER,
                delta = weights.jealousOfHigherTierPenalty,
            )
        }

        if ("indifferent" in traitsA || "indifferent" in traitsB) {
            reasons += CompatibilityReason(
                code = CompatibilityReasonCode.INDIFFERENT_TEMPERAMENT,
                delta = weights.indifferentPenalty,
            )
        }
    }
}
