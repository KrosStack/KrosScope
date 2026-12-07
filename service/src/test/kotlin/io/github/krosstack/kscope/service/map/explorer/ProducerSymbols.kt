package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.Visibility

/** Producer kinds, categories, flags and containment, with locations remapped to the explorer's test file. */
internal class ProducerSymbols(private val fixture: ExplorerFixture = ExplorerFixture()) {
    val kotlin: List<Symbol> = kotlinDeclarations()
    val java: List<Symbol> = javaDeclarations()
    val proto: List<Symbol> = protoDeclarations()
    val openApi: List<Symbol> = openApiDeclarations()
    val sql: List<Symbol> = sqlDeclarations()
    val room: List<Symbol> = roomDeclarations()
    val contracts: List<Symbol> = contractDeclarations()
    val resources: List<Symbol> = resourceDeclarations()
    val all: List<Symbol> = kotlin + java + proto + openApi + sql + room + contracts + resources

    // Kotlin worker golden/declaration-shapes.jsonl and golden/visibility-flags.jsonl.
    private fun kotlinDeclarations(): List<Symbol> {
        val owner = symbol("shapes/Circle#", "kotlin.class", "Circle", SymbolCategory.TYPE)
        val member = symbol("shapes/Circle#radius.", "kotlin.property", "radius", SymbolCategory.VARIABLE, owner)
            .copy(signature = "val radius: Double")
        val base = symbol("flags/Base#", "kotlin.class", "Base", SymbolCategory.TYPE)
            .copy(flags = setOf(SymbolFlag.ABSTRACT))
        val function = symbol("flags/Base#native().", "kotlin.function", "native", SymbolCategory.CALLABLE, base)
            .copy(flags = setOf(SymbolFlag.EXTERNAL), signature = "external fun native(): Int")
        val constructor = symbol(
            "shapes/Circle#`<init>`(Double).",
            "kotlin.constructor",
            "<init>",
            SymbolCategory.CALLABLE,
            owner,
        )
        val names = listOf(
            "Callback" to "interface",
            "Registry" to "object",
            "Marker" to "annotation",
            "Color" to "enum",
            "Names" to "typealias",
        )
        val types = names.map { (name, kind) ->
            symbol("shapes/$name#", "kotlin.$kind", name, SymbolCategory.TYPE)
        }
        return listOf(owner, member, base, function, constructor) + types
    }

    // Kotlin worker golden/mixed-kotlin-java.jsonl.
    private fun javaDeclarations(): List<Symbol> {
        val owner = symbol("mixed/legacy/JavaSupport#", "java.class", "JavaSupport", SymbolCategory.TYPE)
            .copy(flags = setOf(SymbolFlag.OPEN, SymbolFlag.DEPRECATED))
        val method = symbol(
            "mixed/legacy/JavaSupport#fast().",
            "java.method",
            "fast",
            SymbolCategory.CALLABLE,
            owner,
        ).copy(flags = setOf(SymbolFlag.EXTERNAL, SymbolFlag.STATIC))
        val field = symbol("mixed/legacy/JavaSupport#name.", "java.field", "name", SymbolCategory.VARIABLE, owner)
            .copy(signature = "private String name", visibility = Visibility.PRIVATE)
        val types = listOf("Listener" to "interface", "Mode" to "enum", "Pair" to "record", "Tag" to "annotation")
            .map { (name, kind) ->
                symbol("mixed/legacy/JavaSupport#$name#", "java.$kind", name, SymbolCategory.TYPE, owner)
                    .copy(flags = setOf(SymbolFlag.STATIC))
            }
        val constant = symbol(
            "mixed/legacy/JavaSupport#Mode#FAST.",
            "java.enum-constant",
            "FAST",
            SymbolCategory.VARIABLE,
            types.single { it.name == "Mode" },
        ).copy(flags = setOf(SymbolFlag.STATIC))
        return listOf(owner, method, field, constant) + types
    }

    // Schema ProtoProducerTest and ProtoContainerTest; ProtoKinds and ProtoDeclarations.
    private fun protoDeclarations(): List<Symbol> {
        val book = symbol("proto/sample/library/Book#", "proto.message", "Book", SymbolCategory.SCHEMA)
            .copy(signature = "message Book")
        val title = symbol("proto/sample/library/Book#title.", "proto.field", "title", SymbolCategory.SCHEMA, book)
            .copy(signature = "string title = 1", attributes = mapOf("proto.type" to "string", "proto.tag" to "1"))
        val publisher = symbol(
            "proto/sample/library/Book#Publisher#",
            "proto.message",
            "Publisher",
            SymbolCategory.SCHEMA,
            book,
        ).copy(signature = "message Publisher")
        val name = symbol(
            "proto/sample/library/Book#Publisher#name.",
            "proto.field",
            "name",
            SymbolCategory.SCHEMA,
            publisher,
        ).copy(signature = "string name = 1")
        return listOf(book, title, publisher, name)
    }

    // Schema openapi/OpenApiProducerTest; OpenApiKinds and OpenApiDeclarations.
    private fun openApiDeclarations(): List<Symbol> {
        val base = "openapi/`spec/library.yaml`:"
        val document = symbol(base, "openapi.document", "Library API", SymbolCategory.SCHEMA)
            .copy(signature = "openapi 3.0.3")
        val operation = symbol(
            "$base`GET /books`.",
            "openapi.operation",
            "listBooks",
            SymbolCategory.CONTRACT,
            document,
        ).copy(signature = "GET /books")
        val schema = symbol("${base}Book#", "openapi.schema", "Book", SymbolCategory.SCHEMA, document)
            .copy(signature = "schema Book")
        return listOf(document, operation, schema)
    }

    // Schema SqlDelightProducerTest; SqlDelightKinds and SqlDelightDeclarations.
    private fun sqlDeclarations(): List<Symbol> {
        val table = symbol("sqldelight/tables/sample/TaskRow#", "sqldelight.table", "TaskRow", SymbolCategory.SCHEMA)
            .copy(signature = "CREATE TABLE TaskRow")
        val column = symbol(
            "sqldelight/tables/sample/TaskRow#id.",
            "sqldelight.column",
            "id",
            SymbolCategory.SCHEMA,
            table,
        ).copy(signature = "id INTEGER NOT NULL PRIMARY KEY")
        val query = symbol(
            "sqldelight/queries/sample/Task#selectAll.",
            "sqldelight.query",
            "selectAll",
            SymbolCategory.SCHEMA,
        ).copy(signature = "selectAll: SELECT * FROM TaskRow")
        return listOf(table, column, query)
    }

    // Schema RoomSchemaProducerTest; RoomKinds and RoomDeclarations (source origin, generated-artifact evidence).
    private fun roomDeclarations(): List<Symbol> {
        val entity = symbol(
            "room/schema/sample/SettingsDatabase/v1#user_preference#",
            "room.schema.entity",
            "user_preference",
            SymbolCategory.SCHEMA,
        ).copy(evidenceClass = EvidenceClass.GENERATED_ARTIFACT)
        val field = symbol(
            "room/schema/sample/SettingsDatabase/v1#user_preference#name.",
            "room.schema.field",
            "name",
            SymbolCategory.SCHEMA,
            entity,
        ).copy(evidenceClass = EvidenceClass.GENERATED_ARTIFACT)
        return listOf(entity, field)
    }

    // JNI NativeProducerTest and JniLinkerTest; schema ktor/KtorRouteProducerTest and KtorRouteSymbols.
    private fun contractDeclarations(): List<Symbol> {
        val external = kotlin.single { SymbolFlag.EXTERNAL in it.flags }
        val jni = symbol("jni/flags/Base#native().", "jni.function", "Java_flags_Base_native", SymbolCategory.CONTRACT)
            .copy(
                declaration = null,
                origin = SymbolOrigin.Generated("jni", NodeRef.OfSymbol(external.id)),
                evidenceClass = EvidenceClass.CONVENTION,
            )
        val native = symbol(
            "`bridge/checksum.c`:definition:Java_sample_Checksum_crc32.",
            "jni.native-function",
            "Java_sample_Checksum_crc32",
            SymbolCategory.CONTRACT,
        ).copy(
            evidenceClass = EvidenceClass.TEXTUAL,
            attributes = mapOf("jni.role" to "definition"),
        )
        val route = symbol("ktor/`server/Routes.kt`:`GET /tasks`.", "ktor.route", "GET /tasks", SymbolCategory.CONTRACT)
            .copy(
                evidenceClass = EvidenceClass.TEXTUAL,
                attributes = mapOf("ktor.method" to "GET", "ktor.path" to "/tasks"),
            )
        return listOf(jni, native, route)
    }

    // Android golden/producer-values.jsonl and compose golden/res-explicit-facts.jsonl.
    private fun resourceDeclarations(): List<Symbol> {
        val resource = symbol(
            "android/res/string/app_name.",
            "android.resource.string",
            "app_name",
            SymbolCategory.RESOURCE,
        )
        val generated = symbol(
            "sample/ui/resources/priority_low(this:string).",
            "kotlin.property",
            "priority_low",
            SymbolCategory.VARIABLE,
        ).copy(
            signature = "public val Res.string.priority_low: StringResource",
            declaration = null,
            origin = SymbolOrigin.Generated("compose.res", null),
            evidenceClass = EvidenceClass.CONVENTION,
        )
        return listOf(resource, generated) + androidDeclarations(resource)
    }

    // Android rclass/RClassSymbolsTest: generated fields have static flags and an owning nested class.
    private fun androidDeclarations(resource: Symbol): List<Symbol> {
        val origin = SymbolOrigin.Generated("android.r", NodeRef.OfSymbol(resource.id))
        val root = symbol("sample/droid/app/R#", "java.class", "R", SymbolCategory.TYPE).copy(
            declaration = null,
            origin = origin,
            evidenceClass = EvidenceClass.CONVENTION,
        )
        val type = symbol("sample/droid/app/R#string#", "java.class", "string", SymbolCategory.TYPE, root).copy(
            declaration = null,
            flags = setOf(SymbolFlag.STATIC),
            origin = origin,
            evidenceClass = EvidenceClass.CONVENTION,
        )
        val field = symbol(
            "sample/droid/app/R#string#app_name.",
            "java.field",
            "app_name",
            SymbolCategory.VARIABLE,
            type,
        ).copy(
            declaration = null,
            signature = "public static final int app_name",
            flags = setOf(SymbolFlag.STATIC),
            origin = origin,
            evidenceClass = EvidenceClass.CONVENTION,
        )
        return listOf(root, type, field)
    }

    private fun symbol(
        descriptor: String,
        kind: String,
        name: String,
        category: SymbolCategory,
        container: Symbol? = null,
    ): Symbol = fixture.symbol(name).copy(
        id = SymbolId("kscope gradle ${fixture.module.id.value} main $descriptor"),
        kind = SymbolKind(kind, category),
        name = name,
        qualifiedName = name,
        signature = name,
        container = container?.id,
        flags = emptySet(),
        origin = SymbolOrigin.Source,
        visibility = Visibility.PUBLIC,
        scope = Scope(sourceSet = fixture.main.id),
    )
}
