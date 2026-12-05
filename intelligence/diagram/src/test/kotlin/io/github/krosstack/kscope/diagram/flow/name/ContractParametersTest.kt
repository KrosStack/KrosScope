package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ContractParametersTest {
    private val symbols = ProducerNameSymbols()

    @Test
    fun `AIDL method descriptors retain contract parameter types`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:svc main aidl/sample/tasktide/sync/service/" +
                "ISyncService#registerCallback(ISyncCallback).",
            "registerCallback",
            "aidl.method",
        ).copy(kind = SymbolKind("aidl.method", SymbolCategory.CONTRACT))
        assertEquals(listOf("ISyncCallback"), declarationName(symbol).parameterTypes)
    }

    @Test
    fun `JNI contracts retain parameters copied from their external method`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:bridge main jni/sample/tasktide/nativebridge/Checksum#crc32(ByteArray).",
            "Java_sample_tasktide_nativebridge_Checksum_crc32",
            "jni.function",
        )
        assertEquals(listOf("ByteArray"), declarationName(symbol).parameterTypes)
    }

    @Test
    fun `missing method descriptors do not invent zero parameters`() {
        val symbol = symbols.symbol("kscope gradle repo//:app main sample/read.", "read", "kotlin.function")
        assertNull(declarationName(symbol).parameterTypes)
        assertNull(declarationName(symbol.copy(id = SymbolId("legacy.read"))).parameterTypes)
    }
}
