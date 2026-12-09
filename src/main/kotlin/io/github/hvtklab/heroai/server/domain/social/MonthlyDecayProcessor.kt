package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.RelationMetrics
import io.github.hvtklab.heroai.contract.common.id.CommandId
import kotlin.math.roundToInt
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class MonthlyDecayProcessor(
    private val nextCommandId: () -> CommandId = { CommandId("cmd-${Uuid.generateV7()}") },
) {
    /**
     * Evaluates monthly affinity decay for non-protected pairs inactive for more than [INACTIVITY_DAYS_THRESHOLD] days.
     *
     * Complexity: Time `O(R)`, Space `O(D)` where `R = relationships.size` and `D <= R` is the number of decayed pairs.
     */
    fun process(
        currentGameDay: Int,
        relationships: List<Relationship>,
    ): List<MonthlyDecayOutcome> {
        val outcomes = mutableListOf<MonthlyDecayOutcome>()

        for (relationship in relationships) {
            val totalPoints = relationship.metrics.total
            if (totalPoints <= 0) continue
            if (relationship.type in protectedRelations) continue
            if (relationship.lastInteractionDay <= 0) continue
            if ((currentGameDay - relationship.lastInteractionDay) <= INACTIVITY_DAYS_THRESHOLD) continue

            val plannedDrop = maxOf(
                MIN_MONTHLY_DECAY,
                (totalPoints * ANNUAL_DECAY_RATE / 12.0).roundToInt(),
            )
            val actualDrop = minOf(totalPoints, plannedDrop)
            if (actualDrop <= 0) continue

            val delta = RelationMetrics(favor = -actualDrop)
            val updated = relationship.copy(
                metrics = relationship.metrics.copy(
                    favor = (relationship.metrics.favor - actualDrop).coerceAtLeast(0),
                ),
            )

            outcomes += MonthlyDecayOutcome(
                updated = updated,
                delta = delta,
                command = AdjustRelationMetricsCommand(
                    commandId = nextCommandId(),
                    pair = relationship.pair,
                    delta = delta,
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
