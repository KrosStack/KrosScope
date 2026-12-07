package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmOverloadRulesTest {
    private val file = "src/Tasks.kt"
    private val address = GoldAddress(file = file, fqName = "p.Tasks.task", line = 1)

    @Test
    fun `required parameters cannot be omitted even when the remaining types form a subsequence`() {
        val method = method("String,Priority,Long", "001")
        val results = listOf("(String,Long)", "()", "(Priority)", "(String)").map {
            assertIs<AddressResolution.Unmapped>(resolve(listOf(method), it)).reason
        }

        assertEquals(List(4) { UnmappedReason.NO_MATCHING_SYMBOL }, results)
    }

    @Test
    fun `default parameters are removed from right to left across required parameters`() {
        val method = method("String,Int,Long", "101")
        val found = listOf("(String,Int)", "(Int)").map {
            assertIs<AddressResolution.Found>(resolve(listOf(method), it)).node
        }
        val invalid = assertIs<AddressResolution.Unmapped>(resolve(listOf(method), "(Int,Long)"))

        assertEquals(List(2) { NodeRef.OfSymbol(method.id) }, found)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, invalid.reason)
    }

    @Test
    fun `all default parameters generate every prefix including the empty overload`() {
        val method = method("String,Priority,Long", "111")
        val found = listOf("(String,Priority)", "(String)", "()").map {
            assertIs<AddressResolution.Found>(resolve(listOf(method), it)).node
        }

        assertEquals(List(3) { NodeRef.OfSymbol(method.id) }, found)
    }

    @Test
    fun `an annotation without default parameters generates no shortened overloads`() {
        val method = method("String,Priority,Long", "000")
        val results = listOf("(String,Priority)", "(String)", "()").map {
            assertIs<AddressResolution.Unmapped>(resolve(listOf(method), it)).reason
        }

        assertEquals(List(3) { UnmappedReason.NO_MATCHING_SYMBOL }, results)
    }

    @Test
    fun `a false subsequence candidate does not make a valid shortened address ambiguous`() {
        val valid = method("String,Priority,Long", "001")
        val invalid = method("String,Long,Priority", "001")

        val found = assertIs<AddressResolution.Found>(resolve(listOf(valid, invalid), "(String,Priority)"))

        assertEquals(NodeRef.OfSymbol(valid.id), found.node)
    }

    @Test
    fun `repeated types do not allow removing an earlier default before a later default`() {
        val method = method("String,Int,String", "101")
        val invalid = assertIs<AddressResolution.Unmapped>(resolve(listOf(method), "(Int,String)"))
        val found = assertIs<AddressResolution.Found>(resolve(listOf(method), "(String,Int)"))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, invalid.reason)
    }

    @Test
    fun `two genuine generated overloads remain ambiguous`() {
        val first = method("String,Priority,Long", "001")
        val second = method("String,Priority,Int", "001")

        val result = assertIs<AddressResolution.Unmapped>(resolve(listOf(first, second), "(String,Priority)"))

        assertEquals(UnmappedReason.AMBIGUOUS, result.reason)
    }

    private fun method(types: String, defaults: String): Symbol = Graphs.symbol(
        file,
        "p.Tasks.task",
        "kotlin.function",
        1,
        Graphs.method("Tasks", "task", types),
    ).copy(attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to defaults))

    private fun resolve(methods: List<Symbol>, signature: String): AddressResolution = GoldAddressResolver(
        FakeGraph(symbols = methods, artifacts = listOf(Graphs.artifact(file))),
    ).resolve(address.copy(signature = signature))
}
