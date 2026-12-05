package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class JvmOverloadEvidenceTest {
    private val file = "src/Tasks.kt"
    private val address = GoldAddress(file = file, fqName = "p.Tasks.task", signature = "(String)")
    private val method = Graphs.symbol(
        file,
        "p.Tasks.task",
        "kotlin.function",
        1,
        Graphs.method("Tasks", "task", "String,Int"),
    ).copy(signature = "fun task(title: String, flags: Int = 0)")

    @Test
    fun `old stored symbols without parameter defaults report unresolved overload evidence`() {
        val result = assertIs<AddressResolution.Unmapped>(resolver(null).resolve(address))

        assertEquals(UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED, result.reason)
        assertTrue(result.describe().startsWith("jvm-overload-parameters-unresolved:"))
    }

    @Test
    fun `malformed unresolved and mismatched default facts cannot establish overloads`() {
        val results = listOf("unresolved", "0?", "01,", "true,false", "1", "011", "").map {
            assertIs<AddressResolution.Unmapped>(resolver(it).resolve(address)).reason
        }

        assertEquals(List(7) { UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED }, results)
    }

    @Test
    fun `exact signatures do not need default parameter facts`() {
        val found = assertIs<AddressResolution.Found>(resolver(null).resolve(address.copy(signature = "(String,Int)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `signature text cannot override established parameter defaults`() {
        val result = assertIs<AddressResolution.Unmapped>(resolver("00").resolve(address))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, result.reason)
    }

    @Test
    fun `unknown competing overloads prevent an unproven unique match`() {
        val known = method.copy(
            attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "01"),
        )
        val other = Graphs.symbol(
            file,
            "p.Tasks.task",
            "kotlin.function",
            1,
            Graphs.method("Tasks", "task", "String,Long"),
        )
        val unknown = method.copy(
            id = other.id,
            attributes = mapOf("annotations" to "JvmOverloads"),
        )
        val resolver = GoldAddressResolver(FakeGraph(symbols = listOf(known, unknown)))

        val result = assertIs<AddressResolution.Unmapped>(resolver.resolve(address))

        assertEquals(UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED, result.reason)
    }

    private fun resolver(defaults: String?): GoldAddressResolver {
        val attributes = mapOf("annotations" to "JvmOverloads") +
            defaults?.let { mapOf("kotlin.parameter-defaults" to it) }.orEmpty()
        return GoldAddressResolver(FakeGraph(symbols = listOf(method.copy(attributes = attributes))))
    }
}
