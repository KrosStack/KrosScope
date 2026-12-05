package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StructuredFileNotationsTest {
    private fun files(text: String): List<DeclaredFile>? = FileNotations.parse(ParsedExpressions.of(text).structure)

    @Test
    fun `computed directories never supply their literal prefix in either DSL`() {
        val expressions = listOf(
            "fileTree(\"libs/\" + flavor)",
            "fileTree(mapOf(\"dir\" to \"libs/\" + flavor, \"include\" to listOf(\"*.jar\")))",
            "fileTree(dir: 'libs/' + flavor, include: ['*.jar'])",
            "fileTree([dir: 'libs/'.plus(flavor), include: ['*.jar']])",
            "fileTree('libs/'.toString())",
            "fileTree('libs') { exclude { true } }",
        )

        assertTrue(expressions.all { files(it).isNullOrEmpty() })
    }

    @Test
    fun `Kotlin map and collection factories retain complete literals`() {
        val expressions = listOf(
            "mutableMapOf(\"dir\" to \"libs\", \"include\" to mutableListOf(\"*.jar\"))",
            "hashMapOf(\"dir\" to \"libs\", \"include\" to arrayListOf(\"*.jar\"))",
            "linkedMapOf(\"dir\" to \"libs\", \"include\" to hashSetOf(\"*.jar\"))",
            "sortedMapOf(\"dir\" to \"libs\", \"include\" to linkedSetOf(\"*.jar\"))",
            "mapOf(\"dir\" to \"libs\", \"include\" to sortedSetOf(\"*.jar\"))",
            "mapOf(\"dir\" to \"libs\", \"include\" to arrayOf(\"*.jar\"))",
            "mapOf(\"dir\" to \"libs\", \"include\" to listOfNotNull(\"*.jar\"))",
            "mapOf(\"dir\" to \"libs\", \"include\" to setOfNotNull(\"*.jar\"))",
        )
        val selected = expressions.map { files("fileTree($it)")?.single()?.let { file -> file.path to file.include } }

        assertEquals(List(expressions.size) { "libs" to listOf("*.jar") }, selected)
    }

    @Test
    fun `comments in and around directories and patterns obey the DSL parser`() {
        val expressions = listOf(
            "fileTree(/* outer /* nested */ done */ \"libs\") { include(/* pattern */ \"*.jar\") }",
            "fileTree(mapOf(/* map */ \"include\" to listOf(/* pattern */ \"*.jar\"), \"dir\" to /* path */ \"libs\"))",
            "fileTree(/* map */ dir: /* path */ 'libs', include: [/* pattern */ '*.jar'])",
            "fileTree(/* Groovy permits /* here */ 'libs') { include /* pattern */ '*.jar' }",
        )

        assertEquals(List(expressions.size) { "libs" }, expressions.map { files(it)?.singleOrNull()?.path })
    }

    @Test
    fun `empty collections remain readable`() {
        val list = files("fileTree(mapOf(\"dir\" to \"libs\", \"include\" to emptyList<String>()))")
        val set = files("fileTree(mapOf(\"dir\" to \"libs\", \"include\" to emptySet<String>()))")

        assertEquals(listOf(emptyList(), emptyList()), listOf(list?.single()?.include, set?.single()?.include))
    }

    @Test
    fun `map copy constructors retain a structurally literal directory in both DSLs`() {
        val expressions = listOf(
            "fileTree(HashMap(mapOf(\"dir\" to \"libs\", \"include\" to listOf(\"*.jar\"))))",
            "fileTree(LinkedHashMap(mapOf(\"dir\" to \"libs\", \"include\" to listOf(\"*.jar\"))))",
            "fileTree(new HashMap([dir: 'libs', include: ['*.jar']]))",
            "fileTree(new LinkedHashMap([dir: 'libs', include: ['*.jar']]))",
        )

        assertEquals(List(expressions.size) { "libs" }, expressions.map { files(it)?.singleOrNull()?.path })
    }

    @Test
    fun `literal dollar signs never become a root directory interpolation`() {
        val kotlin = files("files(\"\\${'$'}rootDir/libs/a.jar\")")?.single()
        val groovy = files("files('${'$'}rootDir/libs/a.jar')")?.single()

        assertEquals(listOf(false, false), listOf(kotlin?.fromRoot, groovy?.fromRoot))
        assertEquals(listOf("${'$'}rootDir/libs/a.jar", "${'$'}rootDir/libs/a.jar"), listOf(kotlin?.path, groovy?.path))
    }
}
