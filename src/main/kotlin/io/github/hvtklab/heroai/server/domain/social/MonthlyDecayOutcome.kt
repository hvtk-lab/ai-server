package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.common.RelationMetrics

data class MonthlyDecayOutcome(
    val updated: Relationship,
    val delta: RelationMetrics,
    val commands: List<ServerCommand>,
)
