package io.github.krosstack.kscope.benchmark.realrepos.semantic

import io.github.krosstack.kscope.benchmark.TemporaryTree
import io.github.krosstack.kscope.spi.embedding.EmbeddingProtocol
import io.github.krosstack.kscope.spi.embedding.EmbeddingResponse
import io.github.krosstack.kscope.spi.embedding.ModelIdentity
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SemanticWorkerTest {
    private val directory: Path = Files.createTempDirectory("kscope-semantic-worker-test")
    private val worker: Path = directory.resolve("worker")
    private val model: Path = directory.resolve("model")

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(directory)
    }

    private fun install(response: EmbeddingResponse, descriptor: String) {
        Files.createDirectories(model)
        Files.writeString(model.resolve("response.json"), EmbeddingProtocol.encode(response))
        Files.writeString(model.resolve("model.json"), descriptor)
        Files.createDirectories(worker.resolve("lib"))
        jar(worker.resolve("lib/stub.jar"))
    }

    private fun jar(target: Path) {
        val source = directory.resolve("src/io/github/krosstack/kscope/semantic/worker/Main.java")
        Files.createDirectories(source.parent)
        Files.writeString(source, STUB)
        val classes = Files.createDirectories(directory.resolve("classes"))
        val compiler = assertNotNull(ToolProvider.getSystemJavaCompiler())
        assertEquals(0, compiler.run(null, null, null, "-d", classes.toString(), source.toString()))
        JarOutputStream(Files.newOutputStream(target)).use { jar ->
            val name = "io/github/krosstack/kscope/semantic/worker/Main.class"
            jar.putNextEntry(JarEntry(name))
            jar.write(Files.readAllBytes(classes.resolve(name)))
            jar.closeEntry()
        }
    }

    private fun options() = SemanticOptions(
        mapOf(
            "--out" to directory.resolve("out").toString(),
            "--scratch" to directory.resolve("scratch").toString(),
            "--split" to "dev",
            "--worker" to worker.toString(),
            "--model" to model.toString(),
            "--device" to "cpu",
        ),
    )

    @Test
    fun `a model descriptor without a chunk builder version is read with the default`() {
        val identity = ModelIdentity("model", "r1", 4, "int8", 1)
        install(EmbeddingResponse.Ready(EmbeddingProtocol.VERSION, identity), DESCRIPTOR_WITHOUT_BUILDER)

        SemanticWorker(options()).use { worker ->
            assertEquals(1, worker.identity.chunkBuilderVersion)
            assertTrue(worker.identity.revision.startsWith("r1:"))
        }
    }

    @Test
    fun `a rejected startup reports the reason of the worker`() {
        install(EmbeddingResponse.Failed(null, "The CUDA provider is missing"), DESCRIPTOR_WITHOUT_BUILDER)

        val failure = assertFailsWith<IOException> { SemanticWorker(options()) }

        assertTrue(failure.message.orEmpty().contains("The CUDA provider is missing"), failure.message)
    }

    private companion object {
        const val DESCRIPTOR_WITHOUT_BUILDER =
            """{"name":"model","revision":"r1","dimensions":4,"quantization":"int8","pooling":"mean"}"""

        const val STUB = """
            package io.github.krosstack.kscope.semantic.worker;

            public class Main {
                public static void main(String[] args) throws Exception {
                    java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
                    in.readLine();
                    String answer = java.nio.file.Files.readString(java.nio.file.Path.of(args[0], "response.json"));
                    System.out.println(answer.trim());
                    System.out.flush();
                    in.readLine();
                }
            }
        """
    }
}
