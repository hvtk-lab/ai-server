package io.github.hvtklab.heroai.server.domain.social

data class CompatibilityEvaluation(
    val score: Int,
    val reasons: List<CompatibilityReason>,
)
