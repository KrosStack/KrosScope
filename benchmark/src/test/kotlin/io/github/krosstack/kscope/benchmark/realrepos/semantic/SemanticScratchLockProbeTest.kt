package io.github.krosstack.kscope.benchmark.realrepos.semantic

import io.github.krosstack.kscope.benchmark.realrepos.RealCommitTask
import io.github.krosstack.kscope.benchmark.realrepos.RealRepositoryManifest
import io.github.krosstack.kscope.benchmark.realrepos.RealSplit
import io.github.krosstack.kscope.benchmark.realrepos.measurement.CorpusRepository
import io.github.krosstack.kscope.spi.embedding.EmbeddingProvider
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SemanticScratchLockProbeTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `different outputs cannot use a scratch checkout while another run is measuring it`() {
        CorpusRepository("sample").use { repo ->
            val first = repo.commit("First", initialFiles())
            val second = repo.commit("Second", mapOf("src/main/kotlin/Example.kt" to "fun answer() = 2\n"))
            val task = task(first, second)
            val manifest = RealRepositoryManifest(listOf(repo.spec()), listOf(task), emptyMap(), "test")
            val other = manifest.copy(tasks = listOf(task.copy(id = "second", parent = second)))
            val queries = root.resolve("queries/DEV/sample.jsonl")
            Files.createDirectories(queries.parent)
            Files.writeString(
                queries,
                "{\"id\":\"first\",\"paraphrase\":null}\n{\"id\":\"second\",\"paraphrase\":null}\n",
            )
            val delegate = FakeSemanticProvider()
            val provider = object : EmbeddingProvider by delegate {
                override fun embed(texts: List<String>): List<FloatArray> {
                    assertFailsWith<IllegalStateException> {
                        SemanticRun(options("second"), FakeSemanticProvider()).run(other)
                    }
                    return delegate.embed(texts)
                }
            }

            val record = SemanticRun(options("first"), provider).run(manifest).single()

            assertEquals(null, record.failure)
            assertEquals(first, record.task.parent)
        }
    }

    private fun initialFiles(): Map<String, String> = mapOf(
        "settings.gradle.kts" to "rootProject.name = \"sample\"",
        "build.gradle.kts" to "plugins { kotlin(\"jvm\") version \"2.4.20\" }",
        "src/main/kotlin/Example.kt" to "fun answer() = 1\n",
    )

    private fun task(first: String, second: String): RealCommitTask = RealCommitTask(
        "first",
        "sample",
        first,
        second,
        1,
        "answer",
        listOf("src/main/kotlin/Example.kt"),
        RealSplit.DEV,
    )

    private fun options(output: String): SemanticOptions = SemanticOptions(
        mapOf(
            "--out" to root.resolve(output).toString(),
            "--scratch" to root.resolve("scratch").toString(),
            "--split" to "dev",
            "--checkpoint-key" to "a".repeat(64),
            "--paraphrases" to root.resolve("queries").toString(),
        ),
    )
}
