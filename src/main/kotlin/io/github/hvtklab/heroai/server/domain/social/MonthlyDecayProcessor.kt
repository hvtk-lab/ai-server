package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.RelationMetricDeltas
import io.github.hvtklab.heroai.contract.common.id.CommandId
import kotlin.math.roundToInt
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class MonthlyDecayProcessor(
    private val nextCommandId: () -> CommandId = { CommandId("cmd-${Uuid.generateV7()}") },
) {
    fun process(
        currentGameDay: Int,
        pairs: List<SocialPairState>,
    ): List<MonthlyDecayOutcome> {
        val outcomes = mutableListOf<MonthlyDecayOutcome>()

        for (state in pairs) {
            if (state.affinityScore <= 0) continue
            if (state.relationType in protectedRelations) continue
            if (state.lastInteractionDay <= 0) continue
            if ((currentGameDay - state.lastInteractionDay) <= INACTIVITY_DAYS_THRESHOLD) continue

            val plannedDrop = maxOf(
                MIN_MONTHLY_DECAY,
                (state.affinityScore * ANNUAL_DECAY_RATE / 12.0).roundToInt(),
            )
            val newAffinity = (state.affinityScore - plannedDrop).coerceAtLeast(0)
            val actualDrop = state.affinityScore - newAffinity
            if (actualDrop <= 0) continue

            outcomes += MonthlyDecayOutcome(
                pair = state.pair,
                newAffinityScore = newAffinity,
                command = AdjustRelationMetricsCommand(
                    commandId = nextCommandId(),
                    pair = state.pair,
                    deltas = RelationMetricDeltas(favor = -actualDrop),
                ),
            )
        }

        return outcomes
    }

    companion object {
        const val INACTIVITY_DAYS_THRESHOLD = 360
        const val ANNUAL_DECAY_RATE = 0.05
        const val MIN_MONTHLY_DECAY = 3

        private val protectedRelations: Set<HeroRelationType> = setOf(
            HeroRelationType.SWORN_SIBLING,
            HeroRelationType.SPOUSE,
            HeroRelationType.PARENT,
            HeroRelationType.CHILD,
            HeroRelationType.SIBLING,
        )
    }
}
