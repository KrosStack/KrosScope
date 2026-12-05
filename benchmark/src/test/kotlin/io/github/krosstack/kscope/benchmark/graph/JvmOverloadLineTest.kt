package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmOverloadLineTest {
    private val file = "src/Tasks.kt"
    private val address = GoldAddress(file = file, fqName = "p.Tasks.task", signature = "(String)", line = 10)

    @Test
    fun `a declaration line selects an established overload despite uncertainty on another line`() {
        val known = method("String,Int", "01", 10)
        val unknown = method("String,Long", null, 20)

        val found = assertIs<AddressResolution.Found>(resolve(listOf(known, unknown), address))

        assertEquals(NodeRef.OfSymbol(known.id), found.node)
        assertEquals(false, found.approximateLine)
    }

    @Test
    fun `line selection resolves multiple established overloads despite uncertainty elsewhere`() {
        val known = method("String,Int", "01", 10)
        val other = method("String,Boolean", "01", 30)
        val unknown = method("String,Long", null, 20)

        val found = assertIs<AddressResolution.Found>(resolve(listOf(known, other, unknown), address))

        assertEquals(NodeRef.OfSymbol(known.id), found.node)
    }

    @Test
    fun `uncertainty remains when the line selects an unknown candidate or cannot separate candidates`() {
        val known = method("String,Int", "01", 10)
        val unknown = method("String,Long", null, 20)
        val reasons = listOf(20, 30, null).map { line ->
            assertIs<AddressResolution.Unmapped>(resolve(listOf(known, unknown), address.copy(line = line))).reason
        }

        assertEquals(List(3) { UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED }, reasons)
    }

    @Test
    fun `uncertainty on the same line still blocks an established match`() {
        val known = method("String,Int", "01", 10)
        val unknown = method("String,Long", null, 10)

        val result = assertIs<AddressResolution.Unmapped>(resolve(listOf(known, unknown), address))

        assertEquals(UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED, result.reason)
    }

    @Test
    fun `constructor line selection preserves established overloads despite uncertainty elsewhere`() {
        val known = method("String,Int", "01", 10, "<init>")
        val unknown = method("String,Long", null, 20, "<init>")
        val constructorAddress = address.copy(fqName = "p.Tasks", kind = "constructor")

        val found = assertIs<AddressResolution.Found>(resolve(listOf(known, unknown), constructorAddress))

        assertEquals(NodeRef.OfSymbol(known.id), found.node)
    }

    @Test
    fun `extension line selection preserves established overloads despite uncertainty elsewhere`() {
        val known = method("this:String,Int", "01", 10)
        val unknown = method("this:String,Long", null, 20)

        val found = assertIs<AddressResolution.Found>(resolve(listOf(known, unknown), address))

        assertEquals(NodeRef.OfSymbol(known.id), found.node)
    }

    private fun method(types: String, defaults: String?, line: Int, name: String = "task"): Symbol = Graphs.symbol(
        file,
        "p.Tasks.$name",
        if (name == "<init>") "kotlin.constructor" else "kotlin.function",
        line,
        Graphs.method("Tasks", name, types),
    ).copy(
        attributes = mapOf("annotations" to "JvmOverloads") +
            defaults?.let { mapOf("kotlin.parameter-defaults" to it) }.orEmpty(),
    )

    private fun resolve(methods: List<Symbol>, target: GoldAddress): AddressResolution =
        GoldAddressResolver(FakeGraph(symbols = methods)).resolve(target)
}
