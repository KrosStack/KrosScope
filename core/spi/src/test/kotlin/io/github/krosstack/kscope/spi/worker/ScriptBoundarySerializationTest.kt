package io.github.krosstack.kscope.spi.worker

import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ScriptBoundarySerializationTest {
    @Test
    fun `unresolved module settings survive fact JSON and worker batches`() {
        val module = Samples.module.copy(unresolvedSettings = mapOf("compose.resources.publicResClass" to "computed"))
        val fact = Fact.OfModule(module)
        val json = KscopeJson.encodeToString(Fact.serializer(), fact)
        assertEquals(fact, KscopeJson.decodeFromString(Fact.serializer(), json))
        val response = WorkerResponse.Batch("module", Samples.batch.copy(facts = listOf(fact)))
        assertEquals(response, WorkerProtocol.decodeResponse(WorkerProtocol.encode(response)))
    }

    @Test
    fun `every structural expression and lambda flag survives outline JSON and worker messages`() {
        val range = TextRange(1, 1, 2, 1)
        val literal = ScriptExpression.Literal("35", ScriptLiteralKind.NUMBER)
        val access = ScriptExpression.Access("extensions", ScriptExpression.Access("project"))
        val argument = ScriptArgument("sdk", null, "35", literal)
        val call = ScriptCall(
            "configure", "project", listOf(argument), emptyList(), mapOf("sdk" to "35"), range,
            typeArguments = listOf("VersionCatalogsExtension"),
            assignedValues = mapOf("sdk" to ScriptAssignment(argument, range)),
            hasLambda = true,
        )
        val values = listOf(
            literal,
            access,
            ScriptExpression.Call(call, access),
            ScriptExpression.Sequence(listOf(literal)),
            ScriptExpression.Mapping(listOf(argument)),
            ScriptExpression.Entry(access, literal),
            ScriptExpression.Template(listOf(access, literal)),
            ScriptExpression.Unknown,
        )
        val outline = ScriptOutline(listOf(call.copy(arguments = values.map { argument.copy(structure = it) })))
        val json = KscopeJson.encodeToString(ScriptOutline.serializer(), outline)
        assertEquals(outline, KscopeJson.decodeFromString(ScriptOutline.serializer(), json))
        val response = WorkerResponse.Outline("outline", Samples.artifact.ref, outline)
        assertEquals(response, WorkerProtocol.decodeResponse(WorkerProtocol.encode(response)))
    }
}
