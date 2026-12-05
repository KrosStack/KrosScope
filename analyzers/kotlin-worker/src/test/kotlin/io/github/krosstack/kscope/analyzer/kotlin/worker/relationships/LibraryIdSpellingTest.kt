package io.github.krosstack.kscope.analyzer.kotlin.worker.relationships

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyzeAll
import io.github.krosstack.kscope.analyzer.kotlin.worker.relationships
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryIdSpellingTest {
    private val sources = TemporarySources()

    @AfterTest
    fun cleanUp() = sources.close()

    @Test
    fun `a library method overridden in Kotlin and in Java has one identity`() {
        val module = sources.module(
            "KotlinWriter.kt" to """
                package example

                abstract class KotlinWriter : java.io.Writer() {
                    override fun write(chars: CharArray, offset: Int, length: Int) {}
                }
            """.trimIndent(),
            "JavaWriter.java" to """
                package example;

                abstract class JavaWriter extends java.io.Writer {
                    public void write(char[] chars, int offset, int length) {}
                }
            """.trimIndent(),
        )

        val targets = analyzeAll(module).relationships()
            .mapNotNull { (it.resolution as? Resolution.Resolved)?.target }
            .filterIsInstance<NodeRef.OfSymbol>().map { it.id.value }
            .filter { "write" in it }

        assertEquals(2, targets.size, targets.toString())
        assertEquals(1, targets.distinct().size, targets.toString())
    }
}
