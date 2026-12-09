package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.command.PromptPlayerChoiceCommand
import io.github.hvtklab.heroai.contract.bridge.command.SetRelationCommand
import io.github.hvtklab.heroai.contract.bridge.event.DayTickEvent
import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot
import io.github.hvtklab.heroai.contract.bridge.event.HeroStats
import io.github.hvtklab.heroai.contract.common.GameDate
import io.github.hvtklab.heroai.contract.common.HeroGender
import io.github.hvtklab.heroai.contract.common.HeroPair
import io.github.hvtklab.heroai.contract.common.HeroRelationType
import io.github.hvtklab.heroai.contract.common.RelationMetrics
import io.github.hvtklab.heroai.contract.common.id.CommandId
import io.github.hvtklab.heroai.contract.common.id.FactionId
import io.github.hvtklab.heroai.contract.common.id.HeroId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MonthlyMajorEventsProcessorTest {
    @Test
    fun npcSwornBrotherhoodTriggersAtHighPointsAndCompat() {
        var seq = 0
        val processor = MonthlyMajorEventsProcessor(
            random = Random(1),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )
        val faction = FactionId("shu")
        val a = HeroSnapshot(
            heroId = HeroId("hero_a"),
            name = "Hero A",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 25,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine"),
        )
        val b = HeroSnapshot(
            heroId = HeroId("hero_b"),
            name = "Hero B",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 24,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine"),
        )
        val pair = HeroPair.of(a.heroId, b.heroId)
        val result = processor.process(
            event = DayTickEvent(GameDate(190, 6, 1), listOf(a, b)),
            existingRelationships = mapOf(
                pair to Relationship(
                    pair = pair,
                    type = HeroRelationType.CLOSE_FRIEND,
                    metrics = RelationMetrics(favor = 1250),
                    compatibility = DynamicCompatibility(battle = 9, social = 3),
                ),
            ),
            playerHeroId = null,
        )

        val updated = result.updatedRelationships.single()
        assertEquals(HeroRelationType.SWORN_SIBLING, updated.type)
        val setCmd = result.commands.filterIsInstance<SetRelationCommand>().single()
        assertEquals(HeroRelationType.SWORN_SIBLING, setCmd.relationType)
        assertEquals(1, result.memories.size)
    }

    @Test
    fun npcConfessionAndMarriageRespectAgeAndGenderAndProgressToSpouse() {
        var seq = 0
        val processor = MonthlyMajorEventsProcessor(
            random = Random(1),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )
        val faction = FactionId("wu")
        val suitor = HeroSnapshot(
            heroId = HeroId("hero_zhouyu"),
            name = "Zhou Yu",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 24,
            isCivil = true,
            stats = HeroStats(intelligence = 96, charm = 95),
            traits = listOf("LikeWine"),
        )
        val target = HeroSnapshot(
            heroId = HeroId("hero_xiaoqiao"),
            name = "Xiao Qiao",
            factionId = faction,
            gender = HeroGender.FEMALE,
            age = 20,
            stats = HeroStats(valor = 85, charm = 95),
            traits = listOf("LikeWine"),
        )
        val pair = HeroPair.of(suitor.heroId, target.heroId)

        val confessionResult = processor.process(
            event = DayTickEvent(GameDate(194, 4, 1), listOf(suitor, target)),
            existingRelationships = mapOf(
                pair to Relationship(
                    pair = pair,
                    type = HeroRelationType.CLOSE_FRIEND,
                    metrics = RelationMetrics(favor = 950),
                    compatibility = DynamicCompatibility(social = 4),
                ),
            ),
            playerHeroId = null,
        )
        val lovers = confessionResult.updatedRelationships.single()
        assertEquals(HeroRelationType.LOVER, lovers.type)
        assertEquals(950 + 80, lovers.metrics.total)

        val marriageResult = processor.process(
            event = DayTickEvent(GameDate(194, 5, 1), listOf(suitor, target)),
            existingRelationships = mapOf(pair to lovers.copy(metrics = RelationMetrics(favor = 1200))),
            playerHeroId = null,
        )
        val spouses = marriageResult.updatedRelationships.single()
        assertEquals(HeroRelationType.SPOUSE, spouses.type)
        assertTrue(spouses.metrics.total >= 1100)
    }

    @Test
    fun emitsLoveRivalChoiceWhenNpcTargetsPlayersSharedCrush() {
        var seq = 0
        val processor = MonthlyMajorEventsProcessor(
            random = Random(1),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )
        val faction = FactionId("han")
        val player = HeroSnapshot(
            heroId = HeroId("hero_player"),
            name = "Player",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 25,
            stats = HeroStats(valor = 95, charm = 90),
        )
        val suitor = HeroSnapshot(
            heroId = HeroId("hero_lubu"),
            name = "Lu Bu",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 28,
            stats = HeroStats(valor = 100, charm = 70),
            traits = listOf("LikeWine"),
        )
        val crush = HeroSnapshot(
            heroId = HeroId("hero_diaochan"),
            name = "Diao Chan",
            factionId = faction,
            gender = HeroGender.FEMALE,
            age = 20,
            isCivil = true,
            stats = HeroStats(intelligence = 88, charm = 98),
            traits = listOf("LikeWine"),
            nativePlayerMetrics = RelationMetrics(favor = 650),
        )
        val rivalPair = HeroPair.of(suitor.heroId, crush.heroId)
        val result = processor.process(
            event = DayTickEvent(GameDate(192, 3, 1), listOf(player, suitor, crush)),
            existingRelationships = mapOf(
                rivalPair to Relationship(
                    pair = rivalPair,
                    type = HeroRelationType.CLOSE_FRIEND,
                    metrics = RelationMetrics(favor = 900),
                    compatibility = DynamicCompatibility(social = 4),
                ),
            ),
            playerHeroId = player.heroId,
        )

        val prompt = assertIs<PromptPlayerChoiceCommand>(result.commands.single())
        assertEquals(3, prompt.choices.size)
        val ctx = assertIs<PendingChoiceContext.LoveRival>(result.pendingChoices.single())
        assertEquals(RivalContestMode.DUEL, ctx.contestMode)
        assertEquals(suitor.heroId, ctx.suitorId)
        assertEquals(crush.heroId, ctx.crushId)
    }

    @Test
    fun emitsPlayerProposalChoiceWhenNpcProposesToPlayer() {
        var seq = 0
        val processor = MonthlyMajorEventsProcessor(
            random = Random(1),
            nextCommandId = { CommandId("cmd-${++seq}") },
        )
        val faction = FactionId("shu")
        val player = HeroSnapshot(
            heroId = HeroId("hero_player"),
            name = "Player",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 26,
            stats = HeroStats(valor = 90),
            traits = listOf("LikeWine"),
        )
        val npc = HeroSnapshot(
            heroId = HeroId("hero_zhaoyun"),
            name = "Zhao Yun",
            factionId = faction,
            gender = HeroGender.MALE,
            age = 24,
            stats = HeroStats(valor = 96),
            traits = listOf("LikeWine"),
            nativePlayerMetrics = RelationMetrics(favor = 1300),
        )
        val pair = HeroPair.of(player.heroId, npc.heroId)
        val result = processor.process(
            event = DayTickEvent(GameDate(191, 7, 1), listOf(player, npc)),
            existingRelationships = mapOf(
                pair to Relationship(
                    pair = pair,
                    type = HeroRelationType.CLOSE_FRIEND,
                    metrics = RelationMetrics(favor = 1300),
                    compatibility = DynamicCompatibility(battle = 9, social = 3),
                ),
            ),
            playerHeroId = player.heroId,
        )

        assertIs<PromptPlayerChoiceCommand>(result.commands.single())
        val proposal = assertIs<PendingChoiceContext.Proposal>(result.pendingChoices.single())
        assertEquals(ProposalKind.SWORN, proposal.kind)
        assertEquals(npc.heroId, proposal.npcId)
    }
}
