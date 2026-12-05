package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerIdentity
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.declare.SyntaxFactPass
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnotationIdentityProbeTest {
    @Test
    fun `a wildcard annotation keeps its written arguments beside a qualified namesake`() {
        val text = """
            package acme
            import androidx.room.*
            @other.Entity(tableName = "audit")
            @Entity(tableName = "users")
            class User
        """.trimIndent()
        TemporarySources().use { sources ->
            val module = sources.module("User.kt" to text)
            val batches = ScriptParser().use {
                SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(listOf(module)).toList()
            }

            assertEquals(
                mapOf(
                    "annotations" to "Entity other.Entity",
                    "annotation.Entity.tableName" to "users",
                    "annotation.other.Entity.tableName" to "audit",
                ),
                batches.symbols().single { it.qualifiedName == "acme.User" }.attributes,
            )
        }
    }

    @Test
    fun `qualified annotations with the same short name keep separate arguments`() {
        val text = """
            package acme
            class Dao {
                @androidx.room.Query("SELECT COUNT(*) FROM users")
                @other.Query("SELECT COUNT(*) FROM audit")
                fun count() {}
            }
        """.trimIndent()
        TemporarySources().use { sources ->
            val module = sources.module("Dao.kt" to text)
            val batches = ScriptParser().use {
                SyntaxFactPass(WorkerIdentity.producer, it).batchSequence(listOf(module)).toList()
            }

            assertEquals(
                mapOf(
                    "annotations" to "androidx.room.Query other.Query",
                    "annotation.androidx.room.Query.value" to "SELECT COUNT(*) FROM users",
                    "annotation.other.Query.value" to "SELECT COUNT(*) FROM audit",
                ),
                batches.symbols().single { it.qualifiedName == "acme.Dao.count" }.attributes,
            )
        }
    }
}
