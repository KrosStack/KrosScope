package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import kotlin.test.Test

class KotlinParameterResolutionTest {
    @Test
    fun `Kotlin resolves local namesakes and imported aliases`() {
        assertResolvedParameters(
            "C.kt",
            "package p\nimport other.List as Renamed\nclass List\n" +
                "class C { external fun f(a: List, b: Renamed) }",
            "(Lp/List;Lother/List;)",
            "List.kt" to "package other\nclass List",
        )
    }

    @Test
    fun `Kotlin explicit and qualified standard names ignore local and suffix namesakes`() {
        assertResolvedParameters(
            "C.kt",
            "package p\nimport kotlin.String\nclass C { external fun f(a: String, b: kotlin.String) }",
            "(Ljava/lang/String;Ljava/lang/String;)",
            "Local.kt" to "package p\nclass String",
            "Suffix.kt" to "package unrelated.kotlin\nclass String",
        )
    }

    @Test
    fun `Kotlin unresolved array elements never acquire an Object descriptor`() {
        assertResolvedParameters("C.kt", "class C { external fun f(a: Array<Missing>) }", "unresolved")
    }

    @Test
    fun `Kotlin missing imports do not fall back to a package class or a standard name`() {
        assertResolvedParameters(
            "C.kt",
            "package p\nimport missing.String\nclass C { external fun f(a: String) }",
            "unresolved",
            "String.kt" to "package p\nclass String",
        )
    }

    @Test
    fun `qualified workspace suffix names retain their own Kotlin identity`() {
        assertResolvedParameters(
            "C.kt",
            "class C { external fun f(a: unrelated.kotlin.String, b: kotlin.String) }",
            "(Lunrelated/kotlin/String;Ljava/lang/String;)",
            "String.kt" to "package unrelated.kotlin\nclass String",
        )
    }

    @Test
    fun `resolved Kotlin arrays boxing collections aliases and varargs keep JVM erasure`() {
        assertResolvedParameters(
            "C.kt",
            "typealias Text = String\nclass C { external fun f(a: Int, b: Int?, c: ByteArray, " +
                "d: Array<Int>, e: List<Text>, vararg f: Text) }",
            "(ILjava/lang/Integer;[B[Ljava/lang/Integer;Ljava/util/List;[Ljava/lang/String;)",
        )
    }
}
