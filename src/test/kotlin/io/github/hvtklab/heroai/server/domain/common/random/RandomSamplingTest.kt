package io.github.hvtklab.heroai.server.domain.common.random

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RandomSamplingTest {
    @Test
    fun pickWeightedMatchesExpectedWeightProportionsOverLargeSample() {
        val choices = listOf(
            WeightedChoice("Guan Yu", 5.0),
            WeightedChoice("Zhang Fei", 3.0),
            WeightedChoice("Lu Bu", 2.0),
        )
        val random = Random(2026)
        val counts = mutableMapOf<String, Int>()
        val trials = 10_000

        repeat(trials) {
            val picked = RandomSampling.pickWeighted(choices, random)
            counts[picked] = (counts[picked] ?: 0) + 1
        }

        // Expected: 50% (5000), 30% (3000), 20% (2000) within ±3% tolerance
        assertTrue((counts["Guan Yu"] ?: 0) in 4700..5300, "Unexpected Guan Yu count: ${counts["Guan Yu"]}")
        assertTrue((counts["Zhang Fei"] ?: 0) in 2700..3300, "Unexpected Zhang Fei count: ${counts["Zhang Fei"]}")
        assertTrue((counts["Lu Bu"] ?: 0) in 1700..2300, "Unexpected Lu Bu count: ${counts["Lu Bu"]}")
    }

    @Test
    fun pickWeightedRejectsEmptyOrNonPositiveWeights() {
        assertFailsWith<IllegalArgumentException> {
            RandomSampling.pickWeighted(emptyList<WeightedChoice<String>>(), Random(1))
        }
        assertFailsWith<IllegalArgumentException> {
            RandomSampling.pickWeighted(listOf(WeightedChoice("A", 0.0)), Random(1))
        }
    }

    @Test
    fun forEachPartialShuffledYieldsUniqueItemsStopsEarlyAndIsUniform() {
        val items = listOf("A", "B", "C", "D", "E")
        val random = Random(42)

        // Stops early after 3 items with no duplicates
        val visited = mutableListOf<String>()
        RandomSampling.forEachPartialShuffled(items, random) { item ->
            visited += item
            visited.size < 3
        }
        assertEquals(3, visited.size)
        assertEquals(3, visited.distinct().size)

        // Uniform distribution for first picked item over 5,000 trials (~1,000 each)
        val firstCounts = mutableMapOf<String, Int>()
        repeat(5_000) {
            RandomSampling.forEachPartialShuffled(items, random) { first ->
                firstCounts[first] = (firstCounts[first] ?: 0) + 1
                false
            }
        }
        for (item in items) {
            assertTrue(
                (firstCounts[item] ?: 0) in 850..1150,
                "Expected uniform ~1000 for $item, got ${firstCounts[item]}",
            )
        }
    }
}
