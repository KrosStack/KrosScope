package io.github.krosstack.kscope.semantic.store

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.semantic.SemanticFixture
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GenerationFileTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `round trip retains metadata vectors and identical bytes`() {
        val expected = SemanticFixture().apply { file() }.generation()
        val file = directory.resolve("generation.bin")
        expected.write(file)
        val actual = assertNotNull(GenerationFile.read(file))
        assertEquals(expected.header, actual.header)
        assertEquals(expected.chunks.map { it.chunk.nodes }, actual.chunks.map { it.chunk.nodes })
        assertContentEquals(expected.chunks.single().vector.bytes, actual.chunks.single().vector.bytes)
        assertContentEquals(expected.bytes(), actual.bytes())
    }

    @Test
    fun `a chunk shared by many symbols survives a round trip`() {
        val seed = SemanticFixture().apply { file() }.generation()
        val entry = seed.chunks.single()
        val nodes = List(NODE_COUNT) { NodeRef.OfSymbol(SymbolId("symbol-$it-" + "x".repeat(NODE_NAME_LENGTH))) }
        val expected = GenerationFile(seed.header, listOf(entry.copy(chunk = entry.chunk.copy(nodes = nodes))))
        val file = directory.resolve("generation.bin")
        expected.write(file)

        val actual = assertNotNull(GenerationFile.read(file))

        assertEquals(nodes.toSet(), actual.chunks.single().chunk.nodes.toSet())
    }

    @Test
    fun `truncated corrupt and foreign files count as absent`() {
        val generation = SemanticFixture().apply { file() }.generation()
        val file = directory.resolve("generation.bin")
        val bytes = generation.bytes()
        Files.write(file, bytes.copyOf(bytes.size - 1))
        assertNull(GenerationFile.read(file))
        Files.write(file, bytes.clone().also { it[10] = (it[10].toInt() xor 1).toByte() })
        assertNull(GenerationFile.read(file))
        val foreign = bytes.copyOf(bytes.size - 32).also { it[3] = 3 }
        Files.write(file, foreign + java.security.MessageDigest.getInstance("SHA-256").digest(foreign))
        assertNull(GenerationFile.read(file))
    }

    @Test
    fun `valid digest with wrong header JSON shape counts as absent`() {
        val valid = SemanticFixture().apply { file() }.generation()
        DataInputStream(valid.bytes().inputStream()).use { assertEquals(CURRENT_VERSION, it.readInt()) }
        val file = directory.resolve("generation.bin")
        valid.write(file)
        assertNotNull(GenerationFile.read(file))
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            it.writeInt(CURRENT_VERSION)
            it.writeUTF("[]")
        }
        val payload = buffer.toByteArray()
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(payload)
        Files.write(file, payload + digest)
        assertNull(GenerationFile.read(file))
    }

    private companion object {
        const val CURRENT_VERSION = 2
        const val NODE_COUNT = 1_000
        const val NODE_NAME_LENGTH = 100
    }
}
