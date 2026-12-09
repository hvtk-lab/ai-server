package io.github.hvtklab.heroai.server.domain.common.random

data class WeightedChoice<T>(
    val value: T,
    val weight: Double,
)
