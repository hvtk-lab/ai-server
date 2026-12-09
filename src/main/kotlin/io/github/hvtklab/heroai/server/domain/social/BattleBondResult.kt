package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommand
import io.github.hvtklab.heroai.contract.common.id.HeroId

data class BattleBondResult(
    val commands: List<BridgeCommand> = emptyList(),
    val pairDeltas: Map<SocialPairKey, Int> = emptyMap(),
    val memoryContent: String? = null,
    val participantIds: List<HeroId> = emptyList(),
)
