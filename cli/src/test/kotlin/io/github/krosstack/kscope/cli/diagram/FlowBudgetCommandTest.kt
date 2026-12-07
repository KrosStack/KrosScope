package io.github.krosstack.kscope.cli.diagram

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowBudgetCommandTest {
    @Test
    fun `a reduced declaration budget prints exactly the same flow as the explicit fitting cap`() {
        inDiagramWorkspace { root ->
            val capped = runDiagram(root, "symbol", "run", "--boxes", "2")
            assertEquals(0, capped.statusCode, capped.output)
            val budget = capped.stdout.length.toString()
            val fitted = runDiagram(root, "symbol", "run", "--characters", budget)
            assertEquals(0, fitted.statusCode, fitted.output)
            assertEquals(capped.stdout, fitted.stdout)
            val full = runDiagram(root, "symbol", "run")
            assertTrue(full.stdout.length > capped.stdout.length)
        }
    }

    @Test
    fun `a reduced type budget prints exactly the same flow as the explicit fitting cap`() {
        inDiagramWorkspace { root ->
            val capped = runDiagram(root, "symbol", "Main", "--boxes", "1")
            assertEquals(0, capped.statusCode, capped.output)
            val budget = capped.stdout.length.toString()
            val fitted = runDiagram(root, "symbol", "Main", "--characters", budget)
            assertEquals(0, fitted.statusCode, fitted.output)
            assertEquals(capped.stdout, fitted.stdout)
            assertTrue("1 box" in fitted.stdout)
            assertTrue("1 call not drawn" in fitted.stdout)
            val full = runDiagram(root, "symbol", "Main")
            assertTrue(full.stdout.length > capped.stdout.length)
        }
    }
}
