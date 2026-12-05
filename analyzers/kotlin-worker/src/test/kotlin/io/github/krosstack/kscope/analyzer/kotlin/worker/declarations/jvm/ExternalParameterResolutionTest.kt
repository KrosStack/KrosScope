package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerIdentity
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.declare.SyntaxFactPass
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import kotlin.test.Test
import kotlin.test.assertEquals

class ExternalParameterResolutionTest {
    @Test
    fun `Java resolves local platform namesakes in the declaring package and nested scope`() {
        assertResolvedParameters(
            "C.java",
            "package p; class List {} class C { class String {} native void f(List a, String b); }",
            "(Lp/List;Lp/C\$String;)",
        )
    }

    @Test
    fun `Java explicit platform imports override local namesakes`() {
        assertResolvedParameters(
            "C.java",
            "package p; import java.util.List; import java.lang.String; " +
                "class C { native void f(List a, String b, Class<?> c); }",
            "(Ljava/util/List;Ljava/lang/String;Ljava/lang/Class;)",
            "Names.java" to "package p; class List {} class String {}",
        )
    }

    @Test
    fun `Java ignores unrelated namesakes and qualified package suffixes`() {
        assertResolvedParameters(
            "C.java",
            "package p; class C { native void f(String a, java.lang.String b); }",
            "(Ljava/lang/String;Ljava/lang/String;)",
            "String.java" to "package unrelated.java.lang; public class String {}",
        )
    }

    @Test
    fun `Java missing imports do not fall back to a package class or a standard name`() {
        assertResolvedParameters(
            "C.java",
            "package p; import missing.String; class C { native void f(String a); }",
            "unresolved",
            "String.java" to "package p; class String {}",
        )
    }

    @Test
    fun `ambiguous Java wildcard imports do not select a namesake`() {
        assertResolvedParameters(
            "C.java",
            "package p; import a.*; import b.*; class C { native void f(List a); }",
            "unresolved",
            "a/List.java" to "package a; public class List {}",
            "b/List.java" to "package b; public class List {}",
        )
    }

    @Test
    fun `Java arrays varargs generics and annotated qualified types keep JVM erasure`() {
        assertResolvedParameters(
            "C.java",
            "package p; import java.lang.annotation.*; " +
                "@Target(ElementType.TYPE_USE) @interface A {} " +
                "class C { native void f(int a[], java.lang.@A String b, java.util.List<String>... c); }",
            "([ILjava/lang/String;[Ljava/util/List;)",
        )
    }

    @Test
    fun `syntax producers explicitly leave external parameter types unresolved`() {
        TemporarySources().use { sources ->
            val module = sources.module(
                "C.kt" to "class C { external fun f(a: String) }",
                "J.java" to "class J { native void f(String a); }",
            )
            val symbols = ScriptParser().use {
                SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(listOf(module)).toList().symbols()
            }
            assertEquals(
                listOf("unresolved", "unresolved"),
                symbols.filter { it.name == "f" }.map { it.attributes["jvm.parameter-descriptors"] },
            )
        }
    }
}
