package io.github.hvtklab.heroai.server.domain.social

data class WeightedChoice<T>(
    val value: T,
    val weight: Double,
)
