package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.UsageError
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.service.KrosScope
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class FlowBudgetWalkTest {
    @Test
    fun `a nonmonotone sequence fits at cap two and reports its true minimum below that`() {
        val longName = "r".repeat(100)
        val lastName = "z".repeat(300)
        val source = "fun s() = $longName()\nfun $longName() = b()\nfun b() = $lastName()\nfun $lastName() = 1\n"
        scanned(source) { builder ->
            val request = FlowRequest(longName, boxes = 3)
            val flows = (1..3).map { assertIs<FlowResult.Built>(builder.flow(request.copy(boxes = it))) }
            assertEquals(listOf(363, 314, 382), flows.map { DiagramForm.SEQUENCE.mermaid(it.flow).length })
            val fitted = FlowBudget(314, DiagramForm.SEQUENCE).read(request, builder::flow)
            assertEquals(flows[1], fitted)
            val error = assertFailsWith<UsageError> {
                FlowBudget(313, DiagramForm.SEQUENCE).read(request, builder::flow)
            }
            assertTrue("at least 314 characters" in error.message.orEmpty())
        }
    }

    @Test
    fun `an oversized request skips equivalent caps and a fitting request walks once`() {
        scanned("fun a() = b()\nfun b() = c()\nfun c() = 1\n") { builder ->
            val request = FlowRequest("a", boxes = 500)
            var walks = 0
            val build = { candidate: FlowRequest ->
                walks++
                builder.flow(candidate)
            }
            assertFailsWith<UsageError> { FlowBudget(1, DiagramForm.SEQUENCE).read(request, build) }
            assertTrue(walks in 3..4, "walks: $walks")
            walks = 0
            val full = builder.flow(request)
            assertEquals(full, FlowBudget(Int.MAX_VALUE, DiagramForm.SEQUENCE).read(request, build))
            assertEquals(1, walks)
        }
    }

    private fun scanned(source: String, block: (DiagramBuilder) -> Unit) {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/Top.kt", source)
            KrosScope.open(root).use { service ->
                service.scan()
                block(DiagramBuilder(service.graph()))
            }
        }
    }
}
