package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.common.HeroPair

data class MonthlyDecayOutcome(
    val pair: HeroPair,
    val newAffinityScore: Int,
    val command: ServerCommand,
)
