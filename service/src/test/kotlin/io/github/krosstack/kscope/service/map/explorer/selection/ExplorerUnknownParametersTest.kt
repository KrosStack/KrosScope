package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.flow.role.RoleProof
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExplorerUnknownParametersTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `unknown parameters fall back to the signature for a nonmethod descriptor`() {
        val symbol = fixture.symbol("read").copy(
            id = SymbolId("kscope gradle repo//:app main sample/read."),
            signature = "fun read(value: String)",
        )
        val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
        assertEquals("(value: String)", members.single().rest)
    }

    @Test
    fun `unknown parameters without a signature omit the parameter list`() {
        val symbol = fixture.symbol("read").copy(id = SymbolId("legacy.read"), signature = null)
        val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
        assertNull(members.single().rest)
    }

    @Test
    fun `a method descriptor with unknown parameter metadata still uses the signature`() {
        val symbol = fixture.symbol("read").copy(signature = "fun read(value: String)")
        val declaration = ExplorerDeclaration(
            symbol = symbol,
            name = declarationName(symbol).copy(parameterTypes = null),
            branch = null,
            owner = null,
            role = RoleProof(Role.FUNCTION, "function"),
            isTest = false,
        )
        assertEquals("(value: String)", MemberSignature(declaration).rest())
        val unknown = declaration.copy(symbol = symbol.copy(signature = null))
        assertEquals("", MemberSignature(unknown).rest())
    }

    @Test
    fun `AIDL and JNI contract members show descriptor parameters without signature text`() {
        val aidl = fixture.symbol("registerCallback").copy(
            id = SymbolId(
                "kscope gradle repo//:app main aidl/sample/tasktide/sync/service/" +
                    "ISyncService#registerCallback(ISyncCallback).",
            ),
            kind = SymbolKind("aidl.method", SymbolCategory.CONTRACT),
            signature = null,
        )
        val jni = fixture.symbol("Java_sample_tasktide_nativebridge_Checksum_crc32").copy(
            id = SymbolId("kscope gradle repo//:app main jni/sample/tasktide/nativebridge/Checksum#crc32(ByteArray)."),
            kind = SymbolKind("jni.function", SymbolCategory.CONTRACT),
            signature = null,
        )
        val members = checkNotNull(fixture.map(aidl, jni).explorerSelection(fixture.fileId)).members.orEmpty()
        val rests = members.associate { it.symbol to it.rest }
        assertEquals("(ISyncCallback)", rests[aidl.id.value])
        assertEquals("(ByteArray)", rests[jni.id.value])
    }
}
