package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotationValuesTest {
    @Test
    fun `map factories accept simple names and their declaring package`() {
        val names = listOf("mapOf", "mutableMapOf", "hashMapOf", "linkedMapOf", "sortedMapOf", "emptyMap")
        val values = names.associateWith { name ->
            val argument = if (name == "emptyMap") {
                emptyList()
            } else {
                listOf(
                    ScriptExpression.Entry(ScriptExpression.Literal("dir"), ScriptExpression.Literal("libs")),
                )
            }
            factoryForms("kotlin.collections.$name", argument).map(NotationValues::mapping)
        }
        val expected = names.associateWith { name ->
            val mapping = if (name == "emptyMap") emptyMap() else mapOf("dir" to ScriptExpression.Literal("libs"))
            listOf(mapping, mapping, mapping)
        }

        assertEquals(expected, values)
    }

    @Test
    fun `collection factories accept simple names and their declaring package`() {
        val names = listOf(
            "listOf", "mutableListOf", "arrayListOf", "setOf", "mutableSetOf", "hashSetOf",
            "linkedSetOf", "sortedSetOf",
            "arrayOf", "listOfNotNull", "setOfNotNull", "emptyList", "emptySet",
        )
        val values = names.associateWith { name ->
            val namespace = if (name == "arrayOf") "kotlin" else "kotlin.collections"
            val argument = if (name.startsWith("empty")) emptyList() else listOf(ScriptExpression.Literal("*.jar"))
            factoryForms("$namespace.$name", argument).map(NotationValues::strings)
        }
        val expected = names.associateWith { name ->
            val strings = if (name.startsWith("empty")) emptyList() else listOf("*.jar")
            listOf(strings, strings, strings)
        }

        assertEquals(expected, values)
    }

    @Test
    fun `map copy constructors accept simple names and their declaring package`() {
        val names = listOf(
            "java.util.HashMap",
            "java.util.LinkedHashMap",
            "java.util.TreeMap",
            "kotlin.collections.HashMap",
            "kotlin.collections.LinkedHashMap",
        )
        val mapping = ScriptExpression.Mapping(listOf(ScriptArgument("dir", "libs", "\"libs\"")))
        val values = names.associateWith { name ->
            factoryForms(name, listOf(mapping)).map(NotationValues::mapping)
        }
        val expected = mapOf("dir" to ScriptExpression.Literal("libs"))

        assertEquals(names.associateWith { listOf(expected, expected, expected) }, values)
    }

    @Test
    fun `map factories reject a different package`() {
        val names = listOf("foo.mapOf", "java.util.mapOf", "kotlin.mapOf", "foo.mutableMapOf")
        val values = names.map { name ->
            NotationValues.mapping(
                factory(
                    name,
                    listOf(
                        ScriptExpression.Entry(ScriptExpression.Literal("dir"), ScriptExpression.Literal("libs")),
                    ),
                ),
            )
        }

        assertEquals(List(names.size) { null }, values)
    }

    @Test
    fun `collection factories reject a different package`() {
        val names = listOf("foo.listOf", "kotlin.listOf", "kotlin.collections.arrayOf", "java.util.arrayOf")
        val values = names.map { name ->
            NotationValues.strings(factory(name, listOf(ScriptExpression.Literal("*.jar"))))
        }

        assertEquals(List(names.size) { null }, values)
    }

    @Test
    fun `file tree notation retains directories from qualified and unqualified map factories`() {
        val entry = ScriptExpression.Entry(ScriptExpression.Literal("dir"), ScriptExpression.Literal("libs"))
        val names = listOf("mapOf", "mutableMapOf", "hashMapOf", "linkedMapOf", "sortedMapOf")
        val values = names.associateWith { name ->
            factoryForms("kotlin.collections.$name", listOf(entry)).map {
                FileNotations.parse(factory("fileTree", listOf(it)))?.singleOrNull()?.path
            }
        }
        val invalid = factory("fileTree", listOf(factory("foo.mapOf", listOf(entry))))

        assertEquals(emptyList(), FileNotations.parse(invalid))
        assertEquals(names.associateWith { listOf("libs", "libs", "libs") }, values)
    }

    private fun factoryForms(name: String, arguments: List<ScriptExpression>): List<ScriptExpression.Call> {
        val qualified = factory(name, arguments)
        val simple = name.substringAfterLast('.')
        val receiver = name.substringBeforeLast('.').split('.').fold<String, ScriptExpression?>(null) { access, part ->
            ScriptExpression.Access(part, access)
        }
        return listOf(
            factory(simple, arguments),
            qualified,
            qualified.copy(call = qualified.call.copy(name = simple), receiver = receiver),
        )
    }

    private fun factory(name: String, arguments: List<ScriptExpression>): ScriptExpression.Call = ScriptExpression.Call(
        ScriptCall(
            name,
            null,
            arguments.map { ScriptArgument(null, null, "", it) },
            emptyList(),
            emptyMap(),
            TextRange(1, 1, 1, 1),
        ),
    )

    private fun constructor(name: String, receiver: ScriptExpression): ScriptExpression.Call {
        val mapping = ScriptExpression.Mapping(listOf(ScriptArgument("dir", "libs", "\"libs\"")))
        val call = ScriptCall(
            name,
            null,
            listOf(ScriptArgument(null, null, "mapOf(\"dir\" to \"libs\")", mapping)),
            emptyList(),
            emptyMap(),
            TextRange(1, 1, 1, 1),
        )
        return ScriptExpression.Call(call, receiver)
    }

    @Test
    fun `qualified map constructors accept their exact package receiver`() {
        val java = ScriptExpression.Access("util", ScriptExpression.Access("java"))
        val kotlin = ScriptExpression.Access("collections", ScriptExpression.Access("kotlin"))
        val constructors = listOf(
            constructor("HashMap", java),
            constructor("LinkedHashMap", java),
            constructor("TreeMap", java),
            constructor("HashMap", kotlin),
            constructor("LinkedHashMap", kotlin),
        )

        assertEquals(
            List(constructors.size) { mapOf("dir" to ScriptExpression.Literal("libs")) },
            constructors.map(NotationValues::mapping),
        )
    }

    @Test
    fun `map constructors reject unrelated and computed receivers`() {
        val receivers = listOf(
            ScriptExpression.Access("util"),
            ScriptExpression.Access("util", ScriptExpression.Access("other")),
            ScriptExpression.Access("collections", ScriptExpression.Access("other")),
            ScriptExpression.Access("java", ScriptExpression.Access("other")),
            ScriptExpression.Unknown,
        )

        val mappings = receivers.map { NotationValues.mapping(constructor("HashMap", it)) }
        val kotlin = ScriptExpression.Access("collections", ScriptExpression.Access("kotlin"))

        assertEquals(List(receivers.size) { null }, mappings)
        assertNull(NotationValues.mapping(constructor("TreeMap", kotlin)))
        assertNull(NotationValues.mapping(constructor("util.HashMap", ScriptExpression.Access("java"))))
    }
}
