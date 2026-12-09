package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot

object OfficerProficiencyClassifier {
    private val statThresholds = intArrayOf(40, 55, 70, 85)
    private const val MERIT_PER_TIER = 7_000
    private const val MAX_TIER = 5

    fun classify(hero: HeroSnapshot): OfficerProfile {
        val stats = hero.stats
        val (track, mainStat) = if (!hero.isCivil) {
            when {
                stats.force >= stats.rule && stats.force >= stats.will ->
                    OfficerTrack.VANGUARD to stats.force

                stats.rule >= stats.will ->
                    OfficerTrack.COMMANDER to stats.rule

                else ->
                    OfficerTrack.DEFENDER to (stats.rule + stats.will) / 2
            }
        } else {
            when {
                stats.politics >= stats.wise && stats.politics >= stats.charm ->
                    OfficerTrack.ADMINISTRATOR to stats.politics

                stats.charm >= stats.wise ->
                    OfficerTrack.DIPLOMAT to stats.charm

                else ->
                    OfficerTrack.STRATEGIST to stats.wise
            }
        }

        val statTier = statThresholds.count { mainStat >= it }
        val meritTier = (hero.merit.coerceAtLeast(0) / MERIT_PER_TIER).coerceIn(0, MAX_TIER)

        return OfficerProfile(
            track = track,
            tier = maxOf(statTier, meritTier),
        )
    }
}
