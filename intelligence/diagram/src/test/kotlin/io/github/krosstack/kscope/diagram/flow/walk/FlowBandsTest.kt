package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.walk.state.StateWorld
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class FlowBandsTest {
    @Test
    fun `root project bands name the place for declaration state and type flows`() {
        for (repositoryCount in 1..2) {
            val world = StateWorld()
            world.fixture.call(world.property("state", 1), world.read)
            if (repositoryCount == 2) world.fixture.world.directories["beta"] = "beta"
            val delegate = FlowGraph(world.fixture.world)
            val graph = object : GraphReader by delegate {
                override fun structure(): WorkspaceStructure {
                    val structure = delegate.structure()
                    return structure.copy(
                        modules = structure.modules.map { if (it.path == ":app") it.copy(path = ":") else it },
                    )
                }
            }
            val owner = checkNotNull(world.fixture.world.symbols.getValue(world.root).container)
            val empty = world.fixture.type("Empty")
            for (root in listOf(world.root, owner, empty)) {
                val request = FlowRequest(root.value, withState = true)
                val flow = (DiagramBuilder(graph).flow(request) as FlowResult.Built).flow
                val band = flow.bands.single { it.key == "m:alpha//:app" }
                assertEquals(if (repositoryCount == 1) "root project" else "alpha", band.label)
                assertNull(band.repository)
            }
        }
    }

    @Test
    fun `band order follows dependencies rather than discovery order`() {
        val world = FlowWorld()
        val root = world.function("start", module = "ui")
        val last = world.function("last", module = "storage")
        val middle = world.function("middle", module = "domain")
        world.call(root, last)
        world.call(root, middle, 2)
        world.call(middle, last)
        assertEquals(listOf(":ui", ":domain", ":storage"), world.flow(root).bands.map { it.label })
    }

    @Test
    fun `a module in another repository carries its repository name`() {
        val world = FlowWorld()
        val root = world.function("start")
        val original = world.function("remote", module = "remote")
        val symbol = world.world.symbols.getValue(original)
        val descriptor = (original.identity() as ParsedSymbolId.Valid).identity.descriptor
        val id = SymbolIdentity.workspace(ModuleId("beta//:remote"), "main", descriptor).toSymbolId()
        val location = symbol.declaration
        world.world.symbols[id] = symbol.copy(
            id = id,
            declaration = location?.copy(
                artifact = location.artifact.copy(repository = RepositoryId("beta")),
            ),
        )
        world.call(root, id)
        val graph = crossRepository(FlowGraph(world.world))
        val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals("beta", flow.bands.single { it.label == ":remote" }.repository)
    }

    @Test
    fun `a file outside modules belongs to its repository band`() {
        val world = FlowWorld()
        val root = world.function("rootFile")
        val delegate = FlowGraph(world.world)
        val graph = object : GraphReader by delegate {
            override fun structure(): WorkspaceStructure = delegate.structure().copy(modules = emptyList())
        }
        val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals("alpha", flow.bands.single().label)
        assertNull(flow.bands.single().repository)
    }

    @Test
    fun `bands below a mutual dependency remain below the whole cycle`() {
        val world = FlowWorld()
        val root = world.function("start", module = "ui")
        val last = world.function("last", module = "storage")
        val first = world.function("first", module = "domain")
        val second = world.function("second", module = "bridge")
        val back = world.function("back", module = "domain")
        world.call(root, last)
        world.call(root, first, 2)
        world.call(first, second)
        world.call(second, back)
        world.call(second, last, 2)
        assertEquals(listOf(":ui", ":domain", ":bridge", ":storage"), world.flow(root).bands.map { it.label })
    }

    private fun crossRepository(delegate: FlowGraph): GraphReader = object : GraphReader by delegate {
        override fun structure(): WorkspaceStructure {
            val structure = delegate.structure()
            val repository = structure.repositories.first().copy(
                id = RepositoryId("beta"),
                name = "beta",
                directory = RepoPath("beta"),
            )
            val root = structure.buildRoots.first().copy(id = BuildRootId("beta//"), repository = repository.id)
            val module = structure.modules.single { it.path == ":remote" }.copy(
                id = ModuleId("beta//:remote"),
                buildRoot = root.id,
            )
            return structure.copy(
                repositories = structure.repositories + repository,
                buildRoots = structure.buildRoots + root,
                modules = structure.modules + module,
            )
        }
    }
}
