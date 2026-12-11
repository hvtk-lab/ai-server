package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.ServerCommand
import io.github.hvtklab.heroai.contract.common.RelationMetrics
import io.github.hvtklab.heroai.contract.common.id.CityId
import io.github.hvtklab.heroai.contract.common.i18n.LocalizedText
import io.github.hvtklab.heroai.server.domain.memory.MemoryCategory

data class SocialInteractionOutcome(
    val updated: Relationship,
    val delta: RelationMetrics,
    val kind: SocialInteractionKind,
    val memoryCategory: MemoryCategory,
    val memoryContent: LocalizedText,
    val cityId: CityId?,
    val commands: List<ServerCommand>,
)
