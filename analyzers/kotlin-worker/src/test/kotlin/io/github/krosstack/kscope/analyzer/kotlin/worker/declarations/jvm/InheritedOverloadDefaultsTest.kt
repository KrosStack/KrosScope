package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerIdentity
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyze
import io.github.krosstack.kscope.analyzer.kotlin.worker.declare.SyntaxFactPass
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.jvm.JvmOverloadParameters
import io.github.krosstack.kscope.spi.worker.WorkerModule
import kotlin.test.Test
import kotlin.test.assertEquals

class InheritedOverloadDefaultsTest {
    @Test
    fun `actual functions cannot establish defaults without their expect declarations`() {
        assertText(
            """
            @JvmOverloads actual fun task(j: Int, i: Int) {}
            @JvmOverloads actual fun String.extension(j: Int, i: Int) {}
            actual class Tasks {
                @JvmOverloads actual fun member(j: Int, i: Int) {}
            }
            """.trimIndent(),
            mapOf(
                "task" to listOf("unresolved"),
                "extension" to listOf("unresolved"),
                "Tasks.member" to listOf("unresolved"),
            ),
        )
    }

    @Test
    fun `actual defaults stay unresolved when expect ownership is not resolved`() {
        TemporarySources().use { sources ->
            val common = sources.module(
                "common/Tasks.kt" to "@JvmOverloads expect fun task(j: Int, i: Int = -1)",
            ).let { module ->
                module.copy(
                    name = "common",
                    platform = Platform.COMMON,
                    sourceSets = module.sourceSets.map {
                        it.copy(sourceSet = SourceSetId("${it.module.value}@commonMain"))
                    },
                )
            }
            val actual = sources.module(
                "jvm/Tasks.kt" to "@JvmOverloads actual fun task(j: Int, i: Int) {}",
            ).copy(dependsOn = listOf(common.name))

            assertFacts(listOf(common, actual), mapOf("task" to listOf("01", "unresolved")))
        }
    }

    @Test
    fun `actual constructors cannot establish defaults from local parameter syntax`() {
        assertText(
            """
            actual class Tasks @JvmOverloads actual constructor(j: Int, i: Int) {
                @JvmOverloads actual constructor(j: Int, i: Long) : this(j, i.toInt())
            }
            """.trimIndent(),
            mapOf("Tasks.<init>" to listOf("unresolved", "unresolved")),
        )
    }

    @Test
    fun `overrides cannot establish defaults owned by a base declaration`() {
        assertText(
            """
            open class Base {
                @JvmOverloads open fun task(j: Int, i: Int = -1) {}
            }
            class Tasks : Base() {
                @JvmOverloads override fun task(j: Int, i: Int) {}
            }
            """.trimIndent(),
            mapOf("Base.task" to listOf("01"), "Tasks.task" to listOf("unresolved")),
        )
    }

    @Test
    fun `delegation records only declared methods and leaves explicit overrides unresolved`() {
        assertText(
            """
            interface Contract {
                @JvmOverloads fun task(j: Int, i: Int = -1) {}
            }
            class Delegated(delegate: Contract) : Contract by delegate
            class Explicit(delegate: Contract) : Contract by delegate {
                @JvmOverloads override fun task(j: Int, i: Int) {}
            }
            """.trimIndent(),
            mapOf("Contract.task" to listOf("01"), "Explicit.task" to listOf("unresolved")),
        )
    }

    @Test
    fun `actual typealiases retain only the target declaration default facts`() {
        assertText(
            """
            actual typealias Tasks = Implementation
            class Implementation @JvmOverloads constructor(j: Int, i: Int = -1) {
                @JvmOverloads fun task(j: Int, i: Int) {}
            }
            """.trimIndent(),
            mapOf(
                "Tasks" to listOf(null),
                "Implementation.<init>" to listOf("01"),
                "Implementation.task" to listOf("00"),
            ),
        )
    }

    @Test
    fun `ordinary members and constructor delegation keep their own default facts`() {
        assertText(
            """
            actual class Tasks actual constructor(j: Int) {
                @JvmOverloads constructor(j: Int, i: Long = -1) : this(j)
                @JvmOverloads fun task(j: Int, i: Int = -1) {}
            }
            class Construction @JvmOverloads constructor(j: Int, i: Int = -1) {
                @JvmOverloads constructor(j: Int, i: Long = -1) : this(j, i.toInt())
            }
            """.trimIndent(),
            mapOf(
                "Tasks.<init>" to listOf("01"),
                "Tasks.task" to listOf("01"),
                "Construction.<init>" to listOf("01", "01"),
            ),
        )
    }

    private fun assertText(text: String, expected: Map<String, List<String?>>) {
        TemporarySources().use { sources ->
            assertFacts(listOf(sources.module("Tasks.kt" to text)), expected)
        }
    }

    private fun assertFacts(modules: List<WorkerModule>, expected: Map<String, List<String?>>) {
        val resolved = analyze(modules).symbols()
        val syntax = ScriptParser().use {
            SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(modules).toList().symbols()
        }
        listOf(resolved, syntax).forEach { symbols ->
            val facts = symbols.filter {
                JvmOverloadParameters.isAnnotated(it.attributes) || it.kind.id == "kotlin.typealias"
            }.groupBy { checkNotNull(it.qualifiedName) }.mapValues { (_, declarations) ->
                declarations.map { it.attributes["kotlin.parameter-defaults"] }
            }

            assertEquals(expected, facts)
        }
    }
}
