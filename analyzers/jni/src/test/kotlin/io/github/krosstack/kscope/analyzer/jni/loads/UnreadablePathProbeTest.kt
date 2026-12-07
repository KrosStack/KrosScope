package io.github.krosstack.kscope.analyzer.jni.loads

import io.github.krosstack.kscope.analyzer.jni.NativeFunctionProducer
import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.analyzer.jni.libraries.LibraryTargetProducer
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.FactProducer
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class UnreadablePathProbeTest {
    @Test
    fun `equivalent checkouts emit the same repository relative read error`() {
        val producers = mapOf(
            "bridge/A.kt" to LoadCallProducer(),
            "bridge/native.c" to NativeFunctionProducer(),
            "bridge/CMakeLists.txt" to LibraryTargetProducer(),
        )
        producers.forEach { (path, producer) ->
            val first = notes(path, producer, "checkout-a")
            val second = notes(path, producer, "checkout-b")
            assertEquals(listOf("$path: it could not be read."), first)
            assertEquals(first, second)
        }
    }

    private fun notes(path: String, producer: FactProducer, checkout: String): List<String> {
        val files = object : WorkspaceFiles {
            override fun read(ref: ArtifactRef): ByteArray = throw NoSuchFileException(absolutePath(ref).toString())

            override fun absolutePath(ref: ArtifactRef): Path = Path.of(checkout, ref.path.value).toAbsolutePath()
        }
        return NativeWorkspace(mapOf(path to "content")).produce(producer, readFrom = files)
            .flatMap { it.facts }.filterIsInstance<Fact.OfDiagnostic>().map { it.value.message }
    }
}
