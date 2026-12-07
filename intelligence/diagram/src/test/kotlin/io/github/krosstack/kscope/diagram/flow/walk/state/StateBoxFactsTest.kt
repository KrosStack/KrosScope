package io.github.krosstack.kscope.diagram.flow.walk.state

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class StateBoxFactsTest {
    @Test
    fun `outside names form a stable union while test double counts take the maximum`() {
        val world = StateWorld()
        val seed = world.fixture.flow(world.root).boxes.first()
        val first = seed.copy(outside = listOf("zeta", "alpha"), moreCalls = 1, testDoubles = 4)
        val second = seed.copy(outside = listOf("zeta", "beta"), moreCalls = 3, testDoubles = 2)
        for ((before, observation) in listOf(first to second, second to first)) {
            val merged = StateBoxFacts(before).merge(before, observation, moreCalls = 3)
            assertEquals(listOf("zeta", "alpha", "beta"), merged.outside)
            assertEquals(3, merged.moreCalls)
            assertEquals(4, merged.testDoubles)
            assertEquals(0, StateBoxFacts(before).merge(before, observation, moreCalls = 0).moreCalls)
        }
    }
}
