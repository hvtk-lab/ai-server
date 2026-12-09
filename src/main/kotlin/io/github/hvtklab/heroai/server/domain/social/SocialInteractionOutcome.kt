package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.id.CityId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory

data class SocialInteractionOutcome(
    val pair: HeroPair,
    val participantIds: List<HeroId>,
    val kind: SocialInteractionKind,
    val favorDelta: Int,
    val newAffinityScore: Int,
    val newSocialCompat: Int,
    val memoryCategory: MemoryCategory,
    val memoryContent: String,
    val cityId: CityId?,
    val commands: List<ServerCommand>,
)
