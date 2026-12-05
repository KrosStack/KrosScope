package io.github.krosstack.kscope.service.semantic

import io.github.krosstack.kscope.retrieval.SemanticState
import io.github.krosstack.kscope.retrieval.SemanticStatus
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.semantic.SemanticTestWorkspace.OTHER
import io.github.krosstack.kscope.service.semantic.query.SemanticQueryFixture
import io.github.krosstack.kscope.service.semantic.recovery.SemanticRecovery
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SemanticRuntimeTest {
    @TempDir
    lateinit var root: Path

    private val scratch get() = root.resolveSibling("${root.fileName}-scratch")

    @Test
    fun `idle expiry with indexing off waits for recovery permission`() {
        SemanticQueryFixture(root).use { fixture ->
            val fake = FakeSemanticComponents(root.resolve("components"))
            var clock = 0L
            val recovery = SemanticRecovery { clock }
            SemanticRuntime(fixture.directory, fake::open, fake::unavailable, fixture.workspace, recovery)
                .use { runtime ->
                    runtime.rank("working")
                    assertEquals(1, fake.starts)
                    fake.closeFailure = IOException("Cleanup unavailable")
                    recovery.failed("Startup blocked", true, 0)
                    val notice = recovery.notice
                    clock = 600_000
                    assertFalse(runtime.advance(SemanticIndexingMode.OFF))
                    assertEquals(0, fake.closed)
                    assertEquals(notice, recovery.notice)
                    recovery.reset()
                    fake.closeFailure = null
                    assertFalse(runtime.advance(SemanticIndexingMode.OFF))
                    assertEquals(1, fake.closed)
                }
        }
    }

    @Test
    fun `indexing worker failures retain the five and ten minute waits and finite retry budget`() {
        SemanticQueryFixture(root).use { fixture ->
            fixture.store.publish(fixture.generation(emptyList()))
            val fake = FakeSemanticComponents(root.resolve("components"))
            fake.provider.failEmbedding = true
            var clock = 0L
            val recovery = SemanticRecovery { clock }
            SemanticRuntime(fixture.directory, fake::open, fake::unavailable, fixture.workspace, recovery)
                .use { runtime ->
                    runtime.finish()
                    assertEquals(1, fake.starts)
                    assertFalse(recovery.mayStart(299_999))
                    clock = 300_000
                    runtime.finish()
                    assertEquals(2, fake.starts)
                    assertFalse(recovery.mayStart(899_999))
                    clock = 900_000
                    runtime.finish()
                    assertEquals(3, fake.starts)
                    assertFalse(recovery.mayStart(Long.MAX_VALUE))
                }
        }
    }

    @Test
    fun `three consecutive refresh failures leave the worker retry budget untouched`() {
        val recovery = SemanticRecovery { 0L }
        var refreshes = 0
        val unused = { error("No worker or graph should be needed") }
        val workspace = SemanticWorkspace({ true }, unused, unused, { 0L }, {
            refreshes++
            throw IOException("Refresh unreadable")
        })
        SemanticRuntime(root, unused, { null }, workspace, recovery).use { runtime ->
            repeat(3) { assertFalse(runtime.advance()) }
            assertEquals(3, refreshes)
            assertTrue(runtime.notice.orEmpty().contains("Refresh unreadable"))
            assertNull(recovery.reason)
            assertTrue(recovery.mayStart(0))
            recovery.failed("First worker failure", false, 0)
            assertTrue(recovery.mayStart(300_000))
            recovery.failed("Second worker failure", false, 300_000)
            assertTrue(recovery.mayStart(900_000))
        }
    }

    @Test
    fun `blocked recovery attempts no refresh and preserves its remaining retries`() {
        val recovery = SemanticRecovery { 0L }
        recovery.failed("First worker failure", false, 0)
        val notice = recovery.notice
        var refreshes = 0
        val unused = { error("No worker or graph should be needed") }
        val workspace = SemanticWorkspace({ true }, unused, unused, { 0L }, {
            refreshes++
            throw IOException("Refresh unreadable")
        })
        SemanticRuntime(root, unused, { null }, workspace, recovery).use { runtime ->
            repeat(3) { assertFalse(runtime.advance()) }
            assertEquals(0, refreshes)
            assertEquals(notice, recovery.notice)
            assertFalse(recovery.mayStart(299_999))
            assertTrue(recovery.mayStart(300_000))
            recovery.failed("Second worker failure", false, 300_000)
            assertFalse(recovery.mayStart(899_999))
            assertTrue(recovery.mayStart(900_000))
        }
    }

    @Test
    fun `public advance stays active while publishing zero behind chunks and stops after publication`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(scratch)
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.FOREGROUND).use { it.scan() }
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.DEFERRED).use { scope ->
            scope.scan()
            repeat(scope.graph().artifacts().size) { assertTrue(scope.semantic.advance()) }
            assertEquals<Any>(true, scope.advanceSemanticIndex())
            assertEquals(SemanticState.USED, scope.semanticStatus().state)
            assertEquals(0, scope.semanticStatus().behindChunks)
            assertNull(scope.semanticNotice())
            assertEquals<Any>(false, scope.advanceSemanticIndex())
            assertEquals<Any>(false, scope.advanceSemanticIndex())
        }
    }

    @Test
    fun `unknown inventory size is not reported fresh and the count is exact once known`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(scratch)
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.DEFERRED).use { scope ->
            scope.scan()
            assertEquals(0, fake.opened)
            val seen = mutableListOf<Pair<SemanticStatus, String?>>()
            assertTrue(scope.semantic.advance())
            seen += scope.semanticStatus() to scope.semanticNotice()
            while (scope.semantic.advance()) seen += scope.semanticStatus() to scope.semanticNotice()
            assertEquals(SemanticState.WORKER_UNAVAILABLE, seen.first().first.state)
            assertEquals("Semantic index is preparing.", seen.first().second)
            val behind = seen.map { it.first }.filter { it.state == SemanticState.BEHIND }
            assertTrue(behind.isNotEmpty() && behind.all { it.behindChunks == fake.provider.embedded.size })
            assertEquals(SemanticState.USED, scope.semanticStatus().state)
            assertEquals(0, fake.closed)
        }
    }

    @Test
    fun `late results of a superseded job are discarded`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(scratch)
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.DEFERRED).use { scope ->
            scope.scan()
            scope.semantic.advance()
            scope.semantic.advance()
            SemanticTestWorkspace.write(root, OTHER, "class Other {\n    fun third() = 4\n}\n")
            scope.scan()
            scope.semantic.advance()
            assertEquals(1, fake.closed)
            while (scope.semantic.advance()) continue
            assertEquals(2, fake.opened)
            assertEquals(SemanticState.USED, scope.semanticStatus().state)
            val generations = Files.list(root.resolve(".kscope")).use { files ->
                files.filter { it.fileName.toString().endsWith(".bin") }.count()
            }
            assertEquals(1L, generations)
        }
    }

    @Test
    fun `default options with an installed component embed nothing and open no worker`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(scratch)
        KrosScope.open(root, OpenOptions(), { null }, semanticComponents = fake).use { scope ->
            scope.scan()
            scope.scan(rebuild = true)
            scope.advanceSemanticIndex()
            assertEquals(0, fake.opened)
            assertTrue(fake.provider.embedded.isEmpty() && fake.provider.capCalls == 0)
            val derived = Files.list(root.resolve(".kscope")).use { files ->
                files.map { it.fileName.toString() }.filter { it.startsWith("embeddings") || it.startsWith("semantic") }
                    .sorted().toList()
            }
            assertEquals(listOf("embeddings.lock", "semantic-scan.lock"), derived)
        }
    }

    @Test
    fun `off and missing components start no worker`() {
        SemanticTestWorkspace.create(root)
        val fake = FakeSemanticComponents(scratch)
        SemanticTestWorkspace.open(root, fake, SemanticIndexingMode.OFF).use { scope ->
            scope.scan()
            scope.advanceSemanticIndex()
            assertEquals(0, fake.opened)
            assertTrue(!Files.exists(root.resolve(".kscope/embeddings.json")))
        }
        val missing = FakeSemanticComponents(
            scratch,
            problem = SemanticComponents.Opening.Unavailable(SemanticState.NOT_INSTALLED, "Not installed"),
        )
        SemanticTestWorkspace.open(root, missing, SemanticIndexingMode.FOREGROUND).use { scope ->
            scope.scan()
            assertEquals(SemanticState.NOT_INSTALLED, scope.semanticStatus().state)
            assertNull(scope.semanticNotice())
            assertTrue(missing.provider.embedded.isEmpty())
            assertTrue(!Files.exists(root.resolve(".kscope/embeddings.json")))
        }
    }
}
