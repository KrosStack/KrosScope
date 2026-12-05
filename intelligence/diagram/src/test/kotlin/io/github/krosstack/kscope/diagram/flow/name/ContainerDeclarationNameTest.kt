package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.SymbolDescriptor
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ContainerDeclarationNameTest {
    private val symbols = ProducerNameSymbols()

    @Test
    fun `the container determines the owner independently of the member descriptor`() {
        val owner = "kscope gradle repo//:app main sample/Owner#"
        val symbol = symbols.symbol(
            "kscope gradle repo//:app main sample/Scope#run().",
            "run",
            "kotlin.function",
            owner,
        )
        assertEquals(DeclarationName("run", "Owner", "Owner", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a Kotlin callable without a container has no owner despite its descriptor scope`() {
        val symbol = symbols.symbol("kscope gradle repo//:app main sample/Scope#run().", "run", "kotlin.function")
        assertEquals(DeclarationName("run", null, "Source.kt", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a document container does not own an OpenAPI schema`() {
        val document = "kscope gradle repo//:spec . openapi/`spec/openapi/library.yaml`:"
        val symbol = symbols.symbol("${document}Book#", "Book", "openapi.schema", document, "spec/openapi/library.yaml")
        assertEquals(DeclarationName("Book", null, "library.yaml", null), declarationName(symbol))
    }

    @Test
    fun `a Room field is owned by its entity instead of the schema version`() {
        val entity = "kscope gradle repo//:data:settings . " +
            "room/schema/sample/tasktide/data/settings/SettingsDatabase/v1#user_preference#"
        val symbol = symbols.symbol("${entity}updated_at.", "updated_at", "room.schema.field", entity)
        assertEquals(DeclarationName("updated_at", "user_preference", "user_preference", null), declarationName(symbol))
    }

    @Test
    fun `a SQLDelight column is owned by its table`() {
        val table = "kscope gradle repo//:data:db commonMain sqldelight/tables/sample/tasktide/data/db/TaskRow#"
        val symbol = symbols.symbol("${table}id.", "id", "sqldelight.column", table)
        assertEquals(DeclarationName("id", "TaskRow", "TaskRow", null), declarationName(symbol))
    }

    @Test
    fun `the stored name also wins for language declarations`() {
        val symbol = NameSymbols().symbol(SymbolDescriptor().method("identity")).copy(name = "declared")
        assertEquals("declared", declarationName(symbol).name)
    }
}
