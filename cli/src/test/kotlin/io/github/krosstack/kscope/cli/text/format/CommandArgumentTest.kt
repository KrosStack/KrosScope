package io.github.krosstack.kscope.cli.text.format

import kotlin.test.Test
import kotlin.test.assertEquals

class CommandArgumentTest {
    @Test
    fun `a location stays plain`() {
        assertEquals("lib/src/main/kotlin/A.kt:3", CommandArgument.of("lib/src/main/kotlin/A.kt:3"))
    }

    @Test
    fun `an id with spaces and a hash is one single-quoted argument`() {
        assertEquals("'kotlin lib:A.kt#Twin#class'", CommandArgument.of("kotlin lib:A.kt#Twin#class"))
    }

    @Test
    fun `dollar and backtick are left literal inside single quotes`() {
        assertEquals("'a \$b `c`'", CommandArgument.of("a \$b `c`"))
    }

    @Test
    fun `an apostrophe without double quote metacharacters uses double quotes`() {
        assertEquals("\"user's list\"", CommandArgument.of("user's list"))
    }

    @Test
    fun `an apostrophe with any double quote metacharacter uses POSIX escaping`() {
        for (character in listOf('$', '`', '\\', '"', '!')) {
            assertEquals("'user'\\''s $character list'", CommandArgument.of("user's $character list"))
        }
    }

    @Test
    fun `every apostrophe is escaped when double quotes are unsafe`() {
        assertEquals("'it'\\''s $ and user'\\''s list'", CommandArgument.of("it's $ and user's list"))
    }

    @Test
    fun `an empty value is quoted`() {
        assertEquals("''", CommandArgument.of(""))
    }
}
