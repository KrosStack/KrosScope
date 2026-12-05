package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.model.RelationKind
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkWordsTest {
    @Test
    fun `every model kind has words in both directions`() {
        val expected = listOf(
            "contains" to "contains",
            "refers to" to "is referred to by",
            "calls" to "is called by",
            "extends" to "is extended by",
            "implements" to "is implemented by",
            "overrides" to "is overridden by",
            "imports" to "is imported by",
            "uses as a type" to "is used as a type by",
            "is the actual of" to "is the expected of",
            "generates" to "is generated from",
            "binds to" to "is bound from",
            "declares a dependency on" to "is a declared dependency of",
            "tests" to "is tested by",
            "often changes together with" to "often changes together with",
        )

        assertEquals(expected.size, RelationKind.entries.size)
        RelationKind.entries.zip(expected).forEach { (kind, words) ->
            assertEquals(words.first, LinkWords.outgoing(kind), kind.name)
            assertEquals(words.second, LinkWords.incoming(kind), kind.name)
        }
    }

    @Test
    fun `sub kinds use the approved words in both directions`() {
        val expected = mapOf(
            "references:read" to ("reads" to "is read by"),
            "references:write" to ("writes" to "is written by"),
            "references:callable-reference" to ("passes on as a callback" to "is passed on as a callback by"),
            "binds:native-library" to ("loads native code from" to "provides native code loaded by"),
            "binds:openapi-route" to ("is served by" to "serves"),
            "depends-on:maven-coordinates" to ("depends on, by Maven coordinates" to "is a Maven dependency of"),
            "depends-on:jvm-library" to ("depends on, through a JAR file" to "is the JAR dependency of"),
            "depends-on:generator-input" to ("generates code from" to "is used to generate code in"),
            "depends-on:web-bundle" to ("bundles the web build of" to "is bundled by"),
        )

        expected.forEach { (key, words) ->
            assertEquals(words.first, LinkWords.outgoing(key.substringBefore(':'), key.substringAfter(':')))
            assertEquals(words.second, LinkWords.incoming(key.substringBefore(':'), key.substringAfter(':')))
        }
    }

    @Test
    fun `API operation bindings use words that also describe repositories`() {
        assertEquals("is served by", LinkWords.outgoing(RelationKind.BINDS, "openapi-route"))
        assertEquals("serves", LinkWords.incoming(RelationKind.BINDS, "openapi-route"))
    }

    @Test
    fun `unknown sub kinds fall back to the kind and unknown kinds stay readable`() {
        assertEquals("calls", LinkWords.outgoing("calls", "future"))
        assertEquals("is called by", LinkWords.incoming("calls", "future"))
        assertEquals("future-kind", LinkWords.outgoing("future-kind", "future"))
        assertEquals("future-kind", LinkWords.incoming("future-kind"))
    }
}
