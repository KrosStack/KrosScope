package io.github.krosstack.kscope.service.android

import io.github.krosstack.kscope.analyzer.android.AndroidCapabilities
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.model.CanonicalFacts
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.answerKey
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.service.wiring.DefaultCapabilities
import io.github.krosstack.kscope.spi.BoundaryLinker
import io.github.krosstack.kscope.spi.CapabilityRegistry
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.GraphStore
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ResourceLinkerInputTest {
    @Test
    fun `Kotlin and Java edits skip resource linking and match rebuilds`() {
        SampleWorkspace("viewdroid").use { sample ->
            val index = sample.root.resolve(".kscope")
            val registry = DefaultCapabilities.registry(index)
            val resourceLinker = registry.linkers.single { "android.resource" in it.namespaces }
            var calls = 0
            val counting = object : BoundaryLinker by resourceLinker {
                override fun link(graph: GraphReader, sink: FactSink) {
                    calls++
                    resourceLinker.link(graph, sink)
                }
            }
            val traced = registryWithLinker(registry, counting)
            ScanEngine(traced, WorkspaceConfig(sample.root, index, trusted = false)).use { engine ->
                engine.update()
                assertTrue(engine.update(verify = true).verify?.matches == true)
                val sources = listOf(
                    "app/src/main/kotlin/sample/viewdroid/app/MainActivity.kt",
                    "app/src/main/java/sample/viewdroid/app/Legacy.java",
                )
                sources.forEach { path ->
                    val original = Files.readString(sample.root.resolve(path))
                    val edited = original.replace("return bound.title", "return (bound.title)")
                        .replace("return binding.title;", "return (binding.title);")
                    assertNotEquals(original, edited)
                    val previousCalls = calls
                    sample.write(path, edited)
                    engine.update()
                    assertEquals(previousCalls, calls, path)
                    val verification = engine.update(verify = true).verify
                    assertTrue(verification?.matches == true, "$path: ${verification?.differences}")
                }
            }
        }
    }

    @Test
    fun `removing excluded producers alone and together preserves resource links`() = withGraph { linker, graph, ids ->
        val batches = graph.batches()
        assertFixtureProducers(batches)
        val expected = link(linker, graph)
        assertTrue(expected.isNotEmpty())
        val excluded = batches.filter { it.producer.id !in ids }.groupBy { it.producer.id }
        assertTrue(excluded.isNotEmpty())

        excluded.forEach { (producer, units) ->
            units.forEach { graph.remove(it.producer, it.owner) }
            assertEquals(expected, link(linker, graph), "Resource links depended on excluded producer $producer")
            units.forEach(graph::replace)
        }

        excluded.values.flatten().forEach { graph.remove(it.producer, it.owner) }
        assertEquals(expected, link(linker, graph), "Resource links depended on the excluded producers together")
    }

    @Test
    fun `changing a declared manifest reference changes resource links`() = withGraph { linker, graph, _ ->
        val expected = link(linker, graph)
        val batch = graph.batches().first { batch ->
            batch.producer.id == "kscope.android.manifest" && batch.facts.any(::isResourceReference)
        }
        assertTrue(batch.producer.id in linker.inputProducers)
        val facts = batch.facts.map { fact ->
            if (isResourceReference(fact)) {
                val reference = (fact as Fact.OfSymbolicReference).value
                Fact.OfSymbolicReference(reference.copy(key = "string/gate_missing"))
            } else {
                fact
            }
        }
        graph.replace(batch.copy(facts = facts))

        assertNotEquals(expected, link(linker, graph))
    }

    @Test
    fun `adding a declared resource resolves a previously missing reference`() = withGraph { linker, graph, _ ->
        val batch = graph.batches().first { batch ->
            batch.producer.id == "kscope.android.resources" && batch.facts.any(::isResourceReference)
        }
        assertTrue(batch.producer.id in linker.inputProducers)
        val reference = batch.facts.filterIsInstance<Fact.OfSymbolicReference>().first(::isResourceReference).value
        val changed = Fact.OfSymbolicReference(reference.copy(key = "string/gate_added"))
        val changedFacts = batch.facts - Fact.OfSymbolicReference(reference) + changed
        graph.replace(batch.copy(facts = changedFacts))
        val unresolved = link(linker, graph)
        val sourceSet = graph.structure().sourceSets.single { it.id == reference.scope.sourceSet }
        val template = graph.batches().flatMap { it.facts }.filterIsInstance<Fact.OfSymbol>().first {
            it.value.kind.id == "android.resource.string" && it.value.scope.sourceSet == sourceSet.id
        }.value
        val id = SymbolIdentity.workspace(
            sourceSet.module,
            sourceSet.name,
            SymbolDescriptor().namespace("android").namespace("res").namespace("string").term("gate_added"),
        ).toSymbolId()
        val added = template.copy(id = id, name = "gate_added", qualifiedName = "gate_added")
        graph.replace(batch.copy(facts = changedFacts + Fact.OfSymbol(added)))

        val resolved = link(linker, graph)
        assertNotEquals(unresolved, resolved)
        val answer = resolved.filterIsInstance<Fact.OfRelationship>().single {
            it.value.answerKey() == changed.value.answerKey()
        }.value
        assertEquals(NodeRef.OfSymbol(id), assertIs<Resolution.Resolved>(answer.resolution).target)
    }

    private fun withGraph(block: (BoundaryLinker, GraphStore, Set<String>) -> Unit) {
        SampleWorkspace("viewdroid").use { sample ->
            addComposeModule(sample)
            val index = sample.root.resolve(".kscope")
            val registry = DefaultCapabilities.registry(index)
            val linker = AndroidCapabilities.linkers().single { "android.resource" in it.namespaces }
            val inputs = linker.inputProducers + registry.buildModelProviders.map { it.producer.id }
            ScanEngine(registry, WorkspaceConfig(sample.root, index, trusted = false)).use { engine ->
                engine.update()
                block(linker, engine.graph() as GraphStore, inputs)
            }
        }
    }

    private fun registryWithLinker(registry: CapabilityRegistry, linker: BoundaryLinker) = CapabilityRegistry(
        registry.detectors,
        registry.buildModelProviders,
        registry.synthesizers,
        registry.producers,
        registry.linkers.map { if (it.descriptor.producer.id == linker.descriptor.producer.id) linker else it },
    )

    private fun addComposeModule(sample: SampleWorkspace) {
        val source = Path.of(checkNotNull(javaClass.getResource("/samples/cmp/ui")).toURI())
        Files.walk(source).use { paths ->
            paths.forEach { path ->
                val target = sample.root.resolve("ui").resolve(source.relativize(path).toString())
                if (Files.isDirectory(path)) Files.createDirectories(target) else Files.copy(path, target)
            }
        }
        val settings = Files.readString(sample.root.resolve("settings.gradle.kts"))
        sample.write("settings.gradle.kts", settings + "\ninclude(\":ui\")\n")
    }

    private fun link(linker: BoundaryLinker, graph: GraphStore): List<Fact> {
        val batches = mutableListOf<FactBatch>()
        linker.link(graph) { batches += it }
        return CanonicalFacts.sorted(batches).flatMap { it.facts }
    }

    private fun isResourceReference(fact: Fact): Boolean =
        fact is Fact.OfSymbolicReference && fact.value.namespace == "android.resource"

    private fun assertFixtureProducers(batches: List<FactBatch>) {
        val producers = batches.filter { it.facts.isNotEmpty() }.map { it.producer.id }.toSet()
        val required = setOf(
            "kscope.android.manifest",
            "kscope.android.resources",
            "kscope.compose.resources",
            "kscope.build.gradle.static",
            "kscope.discovery",
        )
        assertTrue(producers.containsAll(required), "Missing fixture producers: ${required - producers}")
        val kinds = batches.flatMap { it.facts }.filterIsInstance<Fact.OfSymbol>().map { it.value.kind.id }.toSet()
        assertTrue("kotlin.class" in kinds && "java.class" in kinds && "compose.resource.string" in kinds)
        assertTrue(
            batches.flatMap { it.facts }.filterIsInstance<Fact.OfSymbol>().any {
                it.value.kind.category == SymbolCategory.RESOURCE
            },
        )
    }
}
