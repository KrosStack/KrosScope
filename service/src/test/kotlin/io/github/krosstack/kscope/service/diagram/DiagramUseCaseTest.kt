package io.github.krosstack.kscope.service.diagram

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.service.KrosScope
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

class DiagramUseCaseTest {
    private fun <T> scanned(
        source: String = "class Lib { fun first() = second(); fun second() = 1 }\n",
        block: (KrosScope) -> T,
    ): T {
        val workspace = Files.createTempDirectory("kscope-diagram-api")
        try {
            write(workspace, "settings.gradle.kts", "include(\":lib\")\n")
            write(workspace, "lib/build.gradle.kts", "")
            write(workspace, "lib/src/main/kotlin/Lib.kt", source)
            return KrosScope.open(workspace).use { scope ->
                scope.scan()
                block(scope)
            }
        } finally {
            workspace.toFile().deleteRecursively()
        }
    }

    private fun write(root: Path, relative: String, text: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.writeString(file, text)
    }

    @Test
    fun `a module that the index does not hold is not found, by path and by id`() {
        scanned { scope ->
            val byPath = scope.diagram(DiagramRequest(DiagramKind.MODULES, ":absent"))
            val byId = scope.diagram(DiagramRequest(DiagramKind.MODULES, "module:absent"))

            assertEquals(DiagramResult.NotFound(":absent"), byPath)
            assertEquals(DiagramResult.NotFound("module:absent"), byId)
        }
    }

    @Test
    fun `a repository that the index does not hold is not found`() {
        scanned { scope ->
            val result = scope.diagram(DiagramRequest(DiagramKind.COMPONENTS, "absent"))

            assertEquals(DiagramResult.NotFound("absent"), result)
        }
    }

    @Test
    fun `a module and a repository that the index holds are drawn, by every name that picks them`() {
        scanned { scope ->
            val structure = scope.graph().structure()
            val module = structure.modules.single { it.path == ":lib" }
            val repository = structure.repositories.single()

            val requests = listOf(
                DiagramRequest(DiagramKind.MODULES, ":lib"),
                DiagramRequest(DiagramKind.MODULES, module.id.value),
                DiagramRequest(DiagramKind.COMPONENTS, repository.name),
                DiagramRequest(DiagramKind.COMPONENTS, repository.id.value),
                DiagramRequest(DiagramKind.MODULES),
            )
            requests.forEach { assertIs<DiagramResult.Built>(scope.diagram(it), it.toString()) }
        }
    }

    @Test
    fun `flow resolves a type and a declaration`() {
        scanned { scope ->
            val type = assertIs<FlowResult.Built>(scope.flow(FlowRequest("Lib"))).flow
            val declaration = assertIs<FlowResult.Built>(scope.flow(FlowRequest("first"))).flow
            assertEquals(FlowKind.TYPE, type.kind)
            assertEquals(FlowKind.DECLARATION, declaration.kind)
            assertEquals(2, declaration.boxes.size)
        }
    }

    @Test
    fun `the flow service returns the walk cap unchanged and preserves not found`() {
        scanned { scope ->
            val flow = assertIs<FlowResult.Built>(scope.flow(FlowRequest("first", boxes = 1))).flow
            assertEquals(1, flow.boxes.size)
            assertEquals(1, flow.boxes.single().moreCalls)
            val built = assertIs<FlowResult.Built>(DiagramBuilder(scope.graph()).flow(FlowRequest("first", boxes = 1)))
            assertEquals(built.flow, flow)
            assertEquals(FlowResult.NotFound("Absent"), scope.flow(FlowRequest("Absent")))
        }
    }

    @Test
    fun `a passed callback is not a repeat when its body is first called in a capped service flow`() {
        val source = "class Lib {\n" +
            "    fun root() { consume(::callback); runner() }\n" +
            "    fun consume(action: () -> Unit) = Unit\n" +
            "    fun runner() = callback()\n" +
            "    fun callback() = tail()\n" +
            "    fun tail() = Unit\n}\n"
        scanned(source) { scope ->
            val request = FlowRequest("root", boxes = 4)
            val built = assertIs<FlowResult.Built>(DiagramBuilder(scope.graph()).flow(request)).flow
            val flow = assertIs<FlowResult.Built>(scope.flow(request)).flow
            assertEquals(built, flow)
            val callback = flow.boxes.single { it.name == "callback" }.key
            val passing = flow.order.single { it.to == callback && it.how == FlowStepKind.PASSES }
            val calling = flow.order.single { it.to == callback && it.how == FlowStepKind.CALLS }
            assertFalse(passing.isRepeat)
            assertFalse(calling.isRepeat)
            assertEquals(4, flow.boxes.size)
            assertEquals(1, flow.boxes.single { it.key == callback }.moreCalls)
        }
    }
}
