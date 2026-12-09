package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.bridge.event.HeroSnapshot

object CompatibilityCalculator {
    private val opposingTraitPairs: List<Pair<String, String>> = listOf(
        "righteous" to "ruthless",
        "loyal" to "treacherous",
        "brave" to "cowardly",
        "humble" to "arrogant",
        "generous" to "greedy",
    )

    fun score(heroA: HeroSnapshot, heroB: HeroSnapshot): Int {
        var total = 0

        if (heroA.factionId != null && heroA.factionId == heroB.factionId) {
            total += 20
        }

        if (heroA.cityId != null && heroA.cityId == heroB.cityId) {
            total += 15
        } else if (heroA.provinceId != null && heroA.provinceId == heroB.provinceId) {
            total += 8
        }

        val traitsA = heroA.traits.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val traitsB = heroB.traits.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        val sharedCount = traitsA.intersect(traitsB).size
        total += (sharedCount * 12).coerceAtMost(36)

        val opposingCount = opposingTraitPairs.count { (left, right) ->
            (left in traitsA && right in traitsB) || (right in traitsA && left in traitsB)
        }
        total -= (opposingCount * 15).coerceAtMost(45)

        return total.coerceIn(-100, 100)
    }
}
