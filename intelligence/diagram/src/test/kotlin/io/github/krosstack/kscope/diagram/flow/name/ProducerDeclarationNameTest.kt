package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.SymbolOrigin
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * Shapes copied from declaration-shapes.jsonl, documentation.jsonl, SqlDelightProducerTest,
 * RoomSchemaProducerTest, OpenApiProducerTest, ProtoContainerTest, JniLinkerTest,
 * KtorRouteProducerTest and ValueResourcesTest in the analyzer tests.
 */
internal class ProducerDeclarationNameTest {
    private val symbols = ProducerNameSymbols()

    @Test
    fun `Kotlin members use their container`() {
        val owner = "kscope gradle sample//:shapes main shapes/Outer#Inner#"
        val symbol = symbols.symbol("${owner}read().", "read", "kotlin.function", owner)
        assertEquals(DeclarationName("read", "Inner", "Inner", emptyList()), declarationName(symbol))
    }

    @Test
    fun `Java members retain callable parameter types`() {
        val owner = "kscope gradle sample//:docs main docs/Documented#"
        val symbol = symbols.symbol("${owner}find(int).", "find", "java.method", owner)
        assertEquals(DeclarationName("find", "Documented", "Documented", listOf("int")), declarationName(symbol))
    }

    @Test
    fun `SQLDelight queries have a file home without an owner`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:data:db commonMain sqldelight/queries/sample/tasktide/data/db/Task#selectAll.",
            "selectAll",
            "sqldelight.query",
            file = "data/db/src/commonMain/sqldelight/sample/tasktide/data/db/Task.sq",
        )
        assertEquals(DeclarationName("selectAll", null, "Task.sq", null), declarationName(symbol))
    }

    @Test
    fun `Room versions do not own entities`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:data:settings . " +
                "room/schema/sample/tasktide/data/settings/SettingsDatabase/v1#user_preference#",
            "user_preference",
            "room.schema.entity",
            file = "data/settings/schemas/sample.tasktide.data.settings.SettingsDatabase/1.json",
        )
        assertEquals(DeclarationName("user_preference", null, "1.json", null), declarationName(symbol))
    }

    @Test
    fun `OpenAPI operations show their operation id without a document owner`() {
        val document = "kscope gradle repo//:spec . openapi/`spec/openapi/library.yaml`:"
        val symbol = symbols.symbol(
            "$document`GET  /books`.",
            "listBooks",
            "openapi.operation",
            document,
            "spec/openapi/library.yaml",
        )
        assertEquals(DeclarationName("listBooks", null, "library.yaml", null), declarationName(symbol))
    }

    @Test
    fun `OpenAPI documents show their stored title`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:spec . openapi/`spec/openapi/library.yaml`:",
            "Library API",
            "openapi.document",
            file = "spec/openapi/library.yaml",
        )
        assertEquals(DeclarationName("Library API", null, "library.yaml", null), declarationName(symbol))
    }

    @Test
    fun `protobuf fields use their declaring message`() {
        val owner = "kscope gradle repo//:lib main proto/sample/library/Book#Publisher#"
        val symbol = symbols.symbol("${owner}name.", "name", "proto.field", owner, "lib/src/main/proto/library.proto")
        assertEquals(DeclarationName("name", "Publisher", "Publisher", null), declarationName(symbol))
    }

    @Test
    fun `JNI contracts show their generated name and generator home`() {
        val name = "Java_sample_tasktide_nativebridge_Checksum_crc32"
        val symbol = symbols.symbol(
            "kscope gradle repo//:bridge main jni/sample/tasktide/nativebridge/Checksum#crc32(ByteArray).",
            name,
            "jni.function",
            file = null,
        ).copy(origin = SymbolOrigin.Generated("jni", null))
        assertEquals(DeclarationName(name, null, "jni", listOf("ByteArray")), declarationName(symbol))
    }

    @Test
    fun `Ktor routes use their declaring file`() {
        val file = "server/src/main/kotlin/sample/tasktide/server/Routes.kt"
        val symbol = symbols.symbol(
            "kscope gradle repo//:server main ktor/`$file`:`GET  /tasks`.",
            "GET /tasks",
            "ktor.route",
            file = file,
        )
        assertEquals(DeclarationName("GET /tasks", null, "Routes.kt", null), declarationName(symbol))
    }

    @Test
    fun `Android resources have no declaring type`() {
        val symbol = symbols.symbol(
            "kscope gradle repo//:app main android/res/string/app_name.",
            "app_name",
            "android.resource.string",
            file = "app/src/main/res/values/strings.xml",
        )
        assertEquals(DeclarationName("app_name", null, "strings.xml", null), declarationName(symbol))
    }
}
