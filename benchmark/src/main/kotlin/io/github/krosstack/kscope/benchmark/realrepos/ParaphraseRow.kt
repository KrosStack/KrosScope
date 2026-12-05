package io.github.krosstack.kscope.benchmark.realrepos

import io.github.krosstack.kscope.model.KscopeJson
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object ParaphraseRow {
    fun parse(line: String): Pair<String, String?> {
        val row = KscopeJson.parseToJsonElement(line) as? JsonObject
        val id = (row?.get("id") as? JsonPrimitive)?.takeIf { it.isString }?.content
        val paraphrase = row?.get("paraphrase") as? JsonPrimitive
        require(id != null && paraphrase != null && (paraphrase is JsonNull || paraphrase.isString)) {
            "Malformed paraphrase row: $line"
        }
        return id to paraphrase.takeUnless { it is JsonNull }?.content
    }
}
