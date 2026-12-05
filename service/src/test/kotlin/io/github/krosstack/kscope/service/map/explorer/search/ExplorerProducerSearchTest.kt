package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerProducerSearchTest {
    private val fixture = ExplorerFixture()
    private val producers = ProducerSymbols(fixture)

    @Test
    fun `search includes native and generated functions and properties but excludes noncode shapes`() {
        val included = setOf(
            "kotlin.class",
            "kotlin.interface",
            "kotlin.enum",
            "kotlin.annotation",
            "kotlin.object",
            "kotlin.typealias",
            "kotlin.function",
            "kotlin.property",
            "java.class",
            "java.interface",
            "java.enum",
            "java.record",
            "java.annotation",
            "java.method",
            "java.field",
            "jni.function",
            "jni.native-function",
        )
        val map = fixture.map(producers.all)

        producers.all.forEach { symbol ->
            val hits = map.explorerSearch(symbol.name).groups.firstOrNull { it.title == "Code" }?.hits.orEmpty()
            val found = hits.any { it.symbol == symbol.id.value }
            val expected = symbol.kind.id in included && symbol.name != "<init>" &&
                symbol !in producers.resources.filter { it.kind.id in setOf("java.class", "java.field") }
            assertEquals(expected, found, symbol.kind.id)
        }
    }
}
