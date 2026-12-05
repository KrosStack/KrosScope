package io.github.krosstack.kscope.analyzer.kotlin.worker.declare

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.spi.worker.WorkerFile
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DeletedSourceProbeTest {
    @Test
    fun `deletion after inventory partition reports the source as missing`() {
        TemporarySources().use { sources ->
            val module = sources.module("Source.kt" to "class Source")
            val sourceSet = module.sourceSets.single()
            val file = sourceSet.files.single()
            val files = object : AbstractList<WorkerFile>() {
                override val size: Int = 1

                override fun get(index: Int): WorkerFile = sourceSet.files[index]

                override fun iterator(): Iterator<WorkerFile> = sequence {
                    yield(file)
                    Files.delete(Path.of(file.absolutePath))
                }.iterator()
            }
            val request = module.copy(sourceSets = listOf(sourceSet.copy(files = files)))

            val read = ScriptParser().use { SyntaxSourceReader(it).sourceSetsOf(listOf(request)).toList() }

            assertEquals(emptyList(), read.single().files)
            assertEquals(listOf(file), read.single().missing)
        }
    }
}
