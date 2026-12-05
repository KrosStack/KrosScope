package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmOverloadCompatibilityTest {
    private val file = "src/Tasks.kt"
    private val address = GoldAddress(file = file, fqName = "p.Tasks.task", signature = "(String)")

    @Test
    fun `incompatible types cannot obscure a known overload when default facts are unavailable`() {
        val known = method("String,Int", "01")
        val found = listOf(null, "unresolved", "0?", "1", "011").map { defaults ->
            val unknown = method("Boolean,Long", defaults)
            assertIs<AddressResolution.Found>(resolve(listOf(known, unknown), address)).node
        }

        assertEquals(List(5) { NodeRef.OfSymbol(known.id) }, found)
    }

    @Test
    fun `unknown defaults cannot reorder or duplicate retained types`() {
        val method = method("String,Int,Long", null)
        val reasons = listOf("(Int,String)", "(String,String)", "(Boolean)").map { signature ->
            assertIs<AddressResolution.Unmapped>(resolve(listOf(method), address.copy(signature = signature))).reason
        }

        assertEquals(List(3) { UnmappedReason.NO_MATCHING_SYMBOL }, reasons)
    }

    @Test
    fun `unknown defaults still leave compatible nonprefix overloads unresolved`() {
        val method = method("String,Int,Long", null)
        val result = resolve(listOf(method), address.copy(signature = "(Int,Long)"))

        assertEquals(
            UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED,
            assertIs<AddressResolution.Unmapped>(result).reason,
        )
    }

    @Test
    fun `unknown extension defaults cannot omit or replace the receiver`() {
        val method = method("this:String,Int,Long", null)
        val reasons = listOf("()", "(Int)", "(Int,Long)").map { signature ->
            assertIs<AddressResolution.Unmapped>(resolve(listOf(method), address.copy(signature = signature))).reason
        }

        assertEquals(List(3) { UnmappedReason.NO_MATCHING_SYMBOL }, reasons)
    }

    @Test
    fun `incompatible constructor types cannot obscure a known generated constructor`() {
        val known = method("String,Int", "01", "<init>")
        val unknown = method("Boolean,Long", null, "<init>")
        val constructorAddress = address.copy(fqName = "p.Tasks", kind = "constructor")

        val found = assertIs<AddressResolution.Found>(resolve(listOf(known, unknown), constructorAddress))

        assertEquals(NodeRef.OfSymbol(known.id), found.node)
    }

    private fun method(types: String, defaults: String?, name: String = "task"): Symbol = Graphs.symbol(
        file,
        "p.Tasks.$name",
        if (name == "<init>") "kotlin.constructor" else "kotlin.function",
        1,
        Graphs.method("Tasks", name, types),
    ).copy(
        attributes = mapOf("annotations" to "JvmOverloads") +
            defaults?.let { mapOf("kotlin.parameter-defaults" to it) }.orEmpty(),
    )

    private fun resolve(methods: List<Symbol>, target: GoldAddress): AddressResolution =
        GoldAddressResolver(FakeGraph(symbols = methods)).resolve(target)
}
