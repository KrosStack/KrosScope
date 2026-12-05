package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import kotlin.test.Test
import kotlin.test.assertEquals

class CommentedFileNotationsTest {
    private fun parsed(text: String) = FileNotations.parse(
        ParsedExpressions.of(text).structure,
    )?.map { Triple(it.path, it.fromRoot, it.tree) }

    @Test
    fun `comments between file literals do not become arguments`() {
        val expected = listOf(Triple("libs/a.jar", false, false), Triple("libs/b.jar", false, false))

        assertEquals(expected, parsed("""files("libs/a.jar", /* "ignored.jar" */ "libs/b.jar")"""))
        assertEquals(expected, parsed("files(\"libs/a.jar\", // vendored\n \"libs/b.jar\")"))
        assertEquals(expected, parsed("""files(/* outer /* nested */ comment */ "libs/a.jar", "libs/b.jar",)"""))
    }

    @Test
    fun `comment delimiters inside a file literal remain part of the path`() {
        assertEquals(
            listOf(Triple("libs/a//b.jar", false, false), Triple("libs/c/*d*/e.jar", false, false)),
            parsed("""files("libs/a//b.jar", /* vendored */ "libs/c/*d*/e.jar")"""),
        )
    }

    @Test
    fun `Groovy block comments terminate at the first closing delimiter`() {
        assertEquals(listOf(Triple("libs/a.jar", false, false)), parsed("files(/* vendored libs/* */ 'libs/a.jar')"))
    }
}
