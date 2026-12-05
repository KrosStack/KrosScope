package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmOverloadAddressTest {
    private val file = "core/src/test/kotlin/p/Fixtures.kt"
    private val method = Graphs.symbol(
        file,
        "p.Fixtures.task",
        "kotlin.function",
        10,
        Graphs.method("Fixtures", "task", "String,Priority,Long"),
    ).copy(
        signature = "fun task(title: String, priority: Priority, dueAt: Long? = null): Task",
        attributes = mapOf(
            "annotations" to "kotlin.jvm.JvmOverloads kotlin.jvm.JvmStatic",
            "kotlin.parameter-defaults" to "001",
        ),
    )
    private val address = GoldAddress(
        fqName = "p.Fixtures.task",
        file = file,
        line = 10,
        signature = "(java.lang.String,p.Priority)",
    )

    @Test
    fun `a generated Java overload maps to its Kotlin source declaration`() {
        val resolver = resolver()

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
        assertEquals(false, found.approximateLine)
    }

    @Test
    fun `a generated overload still checks retained types and their order`() {
        val resolver = resolver()
        val wrongType = resolver.resolve(address.copy(signature = "(Int,Priority)"))
        val wrongOrder = resolver.resolve(address.copy(signature = "(Priority,String)"))
        val repeatedType = resolver.resolve(address.copy(signature = "(String,String)"))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, assertIs<AddressResolution.Unmapped>(wrongType).reason)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, assertIs<AddressResolution.Unmapped>(wrongOrder).reason)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, assertIs<AddressResolution.Unmapped>(repeatedType).reason)
    }

    @Test
    fun `default parameters alone do not declare a Java overload`() {
        val resolver = resolver(method.attributes - "annotations")

        val missing = assertIs<AddressResolution.Unmapped>(resolver.resolve(address))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, missing.reason)
    }

    @Test
    fun `nested default arguments and literal separators do not add parameters`() {
        val resolver = resolver(
            attributes = method.attributes + ("kotlin.parameter-defaults" to "011"),
            signature = "fun task(title: String, priority: Priority = choose(\"(,=)\"), dueAt: Long? = null): Task",
        )

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address.copy(signature = "(String)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a comparison in a default value does not hide a generated overload`() {
        val resolver = resolver(
            signature = "fun task(title: String, priority: Priority, dueAt: Long? = if (1 < 2) null else 0L): Task",
        )

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a truncated signature header does not hide a generated overload`() {
        val header = "fun task(title: String, priority: Priority, dueAt: Long? = \"" +
            "x".repeat(400) + "\".length.toLong()): Task"
        val resolver = resolver(signature = header.take(400) + "...")

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a missing signature header does not hide a generated overload`() {
        val resolver = resolver(signature = null)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `an exact declaration takes precedence over a generated overload match`() {
        val exact = Graphs.symbol(
            file,
            "p.Fixtures.task",
            "kotlin.function",
            10,
            Graphs.method("Fixtures", "task", "String,Priority"),
        )
        val resolver = GoldAddressResolver(
            FakeGraph(symbols = listOf(method, exact), artifacts = listOf(Graphs.artifact(file))),
        )

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(exact.id), found.node)
        assertEquals(false, found.approximateLine)
    }

    private fun resolver(
        attributes: Map<String, String> = method.attributes,
        signature: String? = method.signature,
    ): GoldAddressResolver = GoldAddressResolver(
        FakeGraph(
            symbols = listOf(method.copy(attributes = attributes, signature = signature)),
            artifacts = listOf(Graphs.artifact(file)),
        ),
    )
}
