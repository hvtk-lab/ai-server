package io.github.hvtklab.heroai.server.domain.social

data class PairCompatibility(
    val base: CompatibilityEvaluation,
    val dynamic: DynamicCompatibility,
) {
    val total: Int
        get() = base.score + dynamic.total
}
