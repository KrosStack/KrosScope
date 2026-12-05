package io.github.krosstack.kscope.service.semantic.recovery

import io.github.krosstack.kscope.semantic.store.GenerationFile
import io.github.krosstack.kscope.service.semantic.FakeSemanticComponents
import io.github.krosstack.kscope.service.semantic.SemanticComponents
import io.github.krosstack.kscope.service.semantic.SemanticRun
import io.github.krosstack.kscope.service.semantic.query.SemanticQueryFixture
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SemanticPublicationRetryTest {
    private var clock = 0L

    @Test
    fun `publication retains deferred generation with growing waits and a finite limit`(@TempDir root: Path) {
        var closed = 0
        SemanticQueryFixture(root).use { fixture ->
            val base = fixture.generation(emptyList())
            val readers = (1..3).map { revision ->
                val header = base.header.copy(identity = base.header.identity.copy(revision = "retained-$revision"))
                fixture.store.publish(GenerationFile(header, base.chunks))
                assertNotNull(fixture.store.open(fixture.provider.id))
            }
            val fake = FakeSemanticComponents(root.resolve("components"))
            val ready = assertIs<SemanticComponents.Opening.Ready>(fake.open())
            try {
                SemanticRun(fixture.revision, ready, fixture.workspace, fixture.directory) { clock }
                    .use(::assertDeferredRetries)
            } finally {
                ready.close()
                readers.forEach { it.close() }
            }
            closed = fake.closed
        }
        assertEquals(1, closed)
    }

    private fun assertDeferredRetries(run: SemanticRun) {
        while (run.phase != SemanticRun.Phase.PUBLISHING) run.step()
        assertEquals(SemanticRun.Outcome.WAITING, run.step())
        clock = 1_000
        assertEquals(SemanticRun.Outcome.WAITING, run.step())
        clock = 2_999
        assertEquals(SemanticRun.Outcome.WAITING, run.step())
        clock = 3_000
        val failure = assertFailsWith<IllegalStateException> { run.step() }
        assertTrue(failure.message.orEmpty().contains("retry limit reached: Three generations"))
    }
}
