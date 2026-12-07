package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.diagram.fixture.Declaration
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin

internal class FlowContractWorld {
    val fixture = FlowWorld()
    val external = fixture.function("checksum", fixture.type("Checksum", module = "bridge"))
    val contract = symbol(
        "kscope gradle alpha//:bridge main jni/example/Checksum#checksum().",
        "Java_example_Checksum_checksum",
        "jni.function",
    )
    val native = symbol(
        "kscope gradle alpha//:native main `src/main/checksum.c`:definition:Java_example_Checksum_checksum.",
        "Java_example_Checksum_checksum",
        "jni.native-function",
        "src/main/checksum.c",
    )
    val operation = symbol(
        "kscope gradle alpha//:spec . openapi/`spec/api.yaml`:`GET  /items`.",
        "listItems",
        "openapi.operation",
        "spec/api.yaml",
    )
    val route = symbol(
        "kscope gradle alpha//:server main ktor/`src/main/Routes.kt`:`GET  /items`.",
        "GET /items",
        "ktor.route",
        "src/main/Routes.kt",
    )
    val generated = fixture.function("fetch", module = "api")
    val handler = fixture.function("listItems", module = "server")

    init {
        val source = fixture.world.symbols.getValue(external)
        fixture.world.symbols[external] = source.copy(flags = setOf(SymbolFlag.EXTERNAL))
        generatedFrom(contract, external, "jni")
        generatedFrom(generated, operation, "generator")
        fixture.step(external, contract, RelationKind.GENERATES)
        fixture.step(contract, native, RelationKind.BINDS)
        fixture.step(operation, generated, RelationKind.GENERATES)
        fixture.step(operation, route, RelationKind.BINDS, "openapi-route")
        fixture.call(route, handler)
    }

    fun library(kind: String = "cmake.library"): SymbolId {
        val file = when (kind) {
            "cmake.library" -> "CMakeLists.txt"
            "cargo.library" -> "Cargo.toml"
            "ndk.library" -> "Android.mk"
            else -> error("Unknown native library kind")
        }
        return symbol(
            id = "kscope gradle alpha//:native main `$file`:checksum.",
            name = "checksum",
            kind = kind,
            file = file,
            category = SymbolCategory.BUILD,
        )
    }

    fun load(library: SymbolId): SymbolId {
        val load = symbol(
            id = "kscope gradle alpha//:bridge main `src/main/Native.kt`:load-library:checksum.",
            name = "checksum",
            kind = "jvm.load-library",
            file = "src/main/Native.kt",
        )
        fixture.step(load, library, RelationKind.BINDS, "native-library")
        return load
    }

    private fun generatedFrom(id: SymbolId, source: SymbolId, generator: String) {
        val symbol = fixture.world.symbols.getValue(id)
        fixture.world.symbols[id] = symbol.copy(
            origin = SymbolOrigin.Generated(generator, NodeRef.OfSymbol(source)),
            declaration = null,
            evidenceClass = if (generator == "jni") EvidenceClass.CONVENTION else symbol.evidenceClass,
        )
    }

    private fun symbol(
        id: String,
        name: String,
        kind: String,
        file: String? = null,
        category: SymbolCategory = SymbolCategory.CONTRACT,
    ): SymbolId {
        val identity = checkNotNull((SymbolId(id).identity() as? ParsedSymbolId.Valid)?.identity)
        val declaration = Declaration(
            name,
            SymbolKind(kind, category),
            null,
            identity.unit.substringAfter("//:"),
            file ?: "src/main/Contracts.kt",
        )
        val enrolled = fixture.world.enroll(SymbolId(id), declaration, name)
        val symbol = fixture.world.symbols.getValue(enrolled)
        fixture.world.symbols[enrolled] = symbol.copy(
            declaration = symbol.declaration.takeIf { file != null },
            evidenceClass = if (kind == "openapi.operation") EvidenceClass.STRUCTURAL else EvidenceClass.TEXTUAL,
        )
        return enrolled
    }
}
