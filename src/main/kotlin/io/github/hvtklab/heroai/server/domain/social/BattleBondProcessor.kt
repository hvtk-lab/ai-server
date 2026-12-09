package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.BridgeCommand
import io.github.hvtklab.heroai.contract.bridge.command.NotificationImportance
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.BattleEndedEvent
import io.github.hvtklab.heroai.contract.common.i18n.CityParam
import io.github.hvtklab.heroai.contract.common.i18n.LocalizedText
import io.github.hvtklab.heroai.contract.common.i18n.TextParam
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import java.util.UUID
import kotlin.random.Random

class BattleBondProcessor(
    private val random: Random = Random.Default,
    private val nextCommandId: () -> CommandId = { CommandId("cmd-${UUID.randomUUID()}") },
) {
    fun process(playerHeroId: HeroId, event: BattleEndedEvent): BattleBondResult {
        val comrades = event.comradeIds
            .distinct()
            .filter { it != playerHeroId }
        if (comrades.isEmpty()) {
            return BattleBondResult()
        }

        val commands = mutableListOf<BridgeCommand>()
        val pairDeltas = linkedMapOf<SocialPairKey, Int>()

        for (comradeId in comrades) {
            val favorDelta: Int
            val respectDelta: Int
            val gratitudeDelta: Int
            val approvalDelta: Int

            if (event.won) {
                favorDelta = random.nextInt(4, 9)
                respectDelta = random.nextInt(2, 6)
                gratitudeDelta = random.nextInt(1, 5)
                approvalDelta = random.nextInt(1, 4)
            } else {
                favorDelta = random.nextInt(1, 4)
                respectDelta = 0
                gratitudeDelta = random.nextInt(1, 3)
                approvalDelta = 0
            }

            commands += AdjustRelationMetricsCommand(
                commandId = nextCommandId(),
                heroId = comradeId,
                favorDelta = favorDelta,
                respectDelta = respectDelta,
                gratitudeDelta = gratitudeDelta,
                approvalDelta = approvalDelta,
            )

            pairDeltas[SocialPairKey.of(playerHeroId, comradeId)] =
                favorDelta + respectDelta + gratitudeDelta + approvalDelta
        }

        commands += ShowNotificationCommand(
            commandId = nextCommandId(),
            title = LocalizedText(
                templateKey = if (event.won) "battle.bond.won.title" else "battle.bond.lost.title",
                fallbackText = if (event.won) "Victory Bond" else "Shared Hardship",
            ),
            message = LocalizedText(
                templateKey = if (event.won) "battle.bond.won.body" else "battle.bond.lost.body",
                params = mapOf(
                    "city" to (
                        event.cityId?.let { CityParam(it, event.cityName) }
                            ?: TextParam(event.cityName)
                        ),
                ),
                fallbackText = if (event.won) {
                    "Fought together and won at ${event.cityName}."
                } else {
                    "Endured defeat together at ${event.cityName}."
                },
            ),
            importance = NotificationImportance.DEFAULT,
            subjectHeroId = comrades.first(),
        )

        val memoryContent = if (event.won) {
            "Fought alongside ${comrades.size} comrade(s) and won at ${event.cityName}."
        } else {
            "Fought alongside ${comrades.size} comrade(s) and endured defeat at ${event.cityName}."
        }

        return BattleBondResult(
            commands = commands,
            pairDeltas = pairDeltas,
            memoryContent = memoryContent,
            participantIds = listOf(playerHeroId) + comrades,
        )
    }
}
