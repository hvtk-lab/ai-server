package io.github.hvtklab.heroai.server.domain.social

data class CompatibilityWeights(
    val complementaryTrackBonus: Int = 18,
    val sameTrackBonus: Int = 12,
    val sameBranchBonus: Int = 6,
    val tierDiffTwoPenalty: Int = -6,
    val tierDiffThreePlusPenalty: Int = -14,
    val sharedHobbyBonus: Int = 6,
    val sharedHobbyMaxBonus: Int = 18,
    val wineClashPenalty: Int = -12,
    val bothProudPenalty: Int = -10,
    val jealousOfHigherTierPenalty: Int = -10,
    val indifferentPenalty: Int = -4,
    val sameFactionBonus: Int = 10,
    val minScore: Int = -100,
    val maxScore: Int = 100,
)
