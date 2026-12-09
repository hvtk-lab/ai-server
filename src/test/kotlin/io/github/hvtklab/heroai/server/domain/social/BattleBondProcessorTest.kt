package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.AdjustRelationMetricsCommand
import io.github.hvtklab.heroai.contract.bridge.command.NotificationImportance
import io.github.hvtklab.heroai.contract.bridge.command.ShowNotificationCommand
import io.github.hvtklab.heroai.contract.bridge.event.BattleEndedEvent
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.i18n.CityParam
import io.github.hvtklab.heroai.contract.common.id.CityId
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleBondProcessorTest {
    @Test
    fun returnsEmptyResultWhenNoOtherComradesExist() {
        val processor = BattleBondProcessor(random = Random(42))
        val playerId = HeroId("hero_caocao")
        val result = processor.process(
            playerHeroId = playerId,
            event = BattleEndedEvent(
                date = GameDate(190, 5, 12),
                cityId = CityId("city_xuchang"),
                cityName = "Xuchang",
                won = true,
                comradeIds = listOf(playerId),
            ),
        )

        assertTrue(result.commands.isEmpty())
        assertTrue(result.pairDeltas.isEmpty())
        assertNull(result.memoryContent)
        assertTrue(result.participantIds.isEmpty())
    }

    @Test
    fun generatesDeterministicWonBondCommandsAndNotification() {
        var seq = 0
        val processor = BattleBondProcessor(
            random = Random(1234),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )
        val playerId = HeroId("hero_caocao")
        val xiahou = HeroId("hero_xiahou")
        val xunYu = HeroId("hero_xunyu")

        val result = processor.process(
            playerHeroId = playerId,
            event = BattleEndedEvent(
                date = GameDate(190, 5, 12),
                cityId = CityId("city_guandu"),
                cityName = "Guandu",
                won = true,
                comradeIds = listOf(xiahou, xiahou, playerId, xunYu),
            ),
        )

        assertEquals(3, result.commands.size)
        val adj1 = result.commands[0] as AdjustRelationMetricsCommand
        val adj2 = result.commands[1] as AdjustRelationMetricsCommand
        val note = result.commands[2] as ShowNotificationCommand

        assertEquals(xiahou, adj1.heroId)
        assertEquals(xunYu, adj2.heroId)
        assertTrue(adj1.favorDelta in 4..8)
        assertTrue(adj1.respectDelta in 2..5)
        assertTrue(adj1.gratitudeDelta in 1..4)
        assertTrue(adj1.approvalDelta in 1..3)

        assertEquals("battle.bond.won.title", note.title.templateKey)
        assertEquals("battle.bond.won.body", note.message.templateKey)
        assertEquals(CityParam(CityId("city_guandu"), "Guandu"), note.message.params["city"])
        assertEquals(NotificationImportance.DEFAULT, note.importance)
        assertEquals(xiahou, note.subjectHeroId)

        assertEquals(listOf(playerId, xiahou, xunYu), result.participantIds)
        assertEquals(
            adj1.favorDelta + adj1.respectDelta + adj1.gratitudeDelta + adj1.approvalDelta,
            result.pairDeltas[SocialPairKey.of(playerId, xiahou)],
        )
    }

    @Test
    fun generatesLostBondCommandsWithZeroRespectAndApproval() {
        val processor = BattleBondProcessor(random = Random(7))
        val playerId = HeroId("hero_liubei")
        val zhangFei = HeroId("hero_zhangfei")

        val result = processor.process(
            playerHeroId = playerId,
            event = BattleEndedEvent(
                date = GameDate(190, 8, 4),
                cityId = CityId("city_xiapi"),
                cityName = "Xiapi",
                won = false,
                comradeIds = listOf(zhangFei),
            ),
        )

        val adj = result.commands[0] as AdjustRelationMetricsCommand
        val note = result.commands[1] as ShowNotificationCommand
        assertTrue(adj.favorDelta in 1..3)
        assertEquals(0, adj.respectDelta)
        assertTrue(adj.gratitudeDelta in 1..2)
        assertEquals(0, adj.approvalDelta)
        assertEquals("battle.bond.lost.title", note.title.templateKey)
        assertEquals("battle.bond.lost.body", note.message.templateKey)
    }
}
