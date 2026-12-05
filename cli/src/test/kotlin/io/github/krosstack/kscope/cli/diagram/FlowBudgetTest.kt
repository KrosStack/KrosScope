package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.UsageError
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class FlowBudgetTest {
    @Test
    fun `a budget that fits the requested cap walks exactly once`() {
        val caps = mutableListOf<Int>()
        val request = FlowRequest("run", boxes = 64)
        val result = FlowBudget(Int.MAX_VALUE, DiagramForm.FLOWCHART).read(request) {
            caps += it.boxes
            FlowResult.Built(flow(it.boxes))
        }
        assertEquals(FlowResult.Built(flow(64)), result)
        assertEquals(listOf(64), caps)
    }

    @Test
    fun `descending search chooses the largest fitting cap within the requested walks`() {
        for (form in DiagramForm.entries) {
            val caps = mutableListOf<Int>()
            val budget = form.mermaid(flow(19)).length
            val result = FlowBudget(budget, form).read(FlowRequest("run", boxes = 64)) {
                caps += it.boxes
                FlowResult.Built(flow(it.boxes))
            }
            assertEquals(FlowResult.Built(flow(19)), result)
            assertEquals((64 downTo 19).toList(), caps)
            assertEquals(caps.size, caps.distinct().size)
        }
    }

    @Test
    fun `a budget below every cap reports the smallest length seen`() {
        val form = DiagramForm.SEQUENCE
        val minimum = form.mermaid(flow(1)).length
        val error = assertFailsWith<UsageError> {
            FlowBudget(1, form).read(FlowRequest("run", boxes = 64)) { FlowResult.Built(flow(it.boxes)) }
        }
        assertTrue("at least $minimum characters" in error.message.orEmpty())
    }

    @Test
    fun `a one box request never walks twice even when it does not fit`() {
        var walks = 0
        assertFailsWith<UsageError> {
            FlowBudget(1, DiagramForm.FLOWCHART).read(FlowRequest("run", boxes = 1)) {
                walks++
                FlowResult.Built(flow(it.boxes))
            }
        }
        assertEquals(1, walks)
    }

    private fun flow(cap: Int): Flow = Flow(
        FlowKind.DECLARATION,
        "b0",
        listOf(FlowBand("app", ":app")),
        (0 until cap).map { index ->
            FlowBox(
                key = "b$index",
                name = "step$index",
                role = Role.FUNCTION,
                proof = "kind",
                band = 0,
                row = index,
                depth = index,
            )
        },
        (1 until cap).map { FlowArrow("b${it - 1}", "b$it", FlowStepKind.CALLS) },
        (1 until cap).map { FlowOrderStep("b${it - 1}", "b$it", FlowStepKind.CALLS, depth = it) },
        FlowCounts(cap),
    )
}
