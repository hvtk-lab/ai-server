package io.github.hvtklab.heroai.server.domain.common.random

import kotlin.random.Random

/**
 * Reusable pure random sampling algorithms.
 */
object RandomSampling {
    /**
     * Weighted Roulette Wheel (Fitness Proportionate Selection) in O(n).
     * Each choice is selected with probability `choice.weight / totalWeight`.
     */
    fun <T> pickWeighted(
        choices: List<WeightedChoice<T>>,
        random: Random = Random.Default,
    ): T {
        require(choices.isNotEmpty()) { "choices must not be empty" }
        val totalWeight = choices.sumOf { it.weight }
        require(totalWeight > 0.0) { "totalWeight must be positive, got $totalWeight" }

        var roll = random.nextDouble() * totalWeight
        for (choice in choices) {
            roll -= choice.weight
            if (roll <= 0.0) return choice.value
        }
        return choices.last().value
    }

    /**
     * Fisher-Yates Partial Shuffle in O(k) where k is the number of visited items.
     * Invokes [onNext] for each uniformly sampled unique item and stops early when [onNext] returns `false`.
     */
    fun <T> forEachPartialShuffled(
        items: List<T>,
        random: Random = Random.Default,
        onNext: (T) -> Boolean,
    ) {
        if (items.isEmpty()) return
        val pool = items.toMutableList()
        for (idx in pool.indices) {
            val swapIdx = idx + random.nextInt(pool.size - idx)
            val picked = pool[swapIdx]
            pool[swapIdx] = pool[idx]
            pool[idx] = picked
            if (!onNext(picked)) break
        }
    }
}
