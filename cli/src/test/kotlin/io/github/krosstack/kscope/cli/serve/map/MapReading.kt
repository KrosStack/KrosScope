package io.github.krosstack.kscope.cli.serve.map

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

internal fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

internal fun JsonObject.flag(name: String): Boolean = getValue(name).jsonPrimitive.boolean

internal val JsonObject.version: Int get() = getValue("version").jsonPrimitive.int

internal fun HttpAnswer.labels(): List<String> = treeNodes().map { it.text("label") }.toList()

internal fun HttpAnswer.nodeId(label: String): String = treeNodes().single { it.text("label") == label }.text("id")

internal fun MapAddress.members(node: String): List<JsonObject> =
    get("api/select?node=${URLEncoder.encode(node, Charsets.UTF_8)}").json()
        .getValue("members").jsonArray.map { it.jsonObject }

private fun HttpAnswer.treeNodes(): Sequence<JsonObject> = json().getValue("root").jsonObject.descendants()

private fun JsonObject.descendants(): Sequence<JsonObject> = sequence {
    yield(this@descendants)
    get("children")?.jsonArray.orEmpty().forEach { yieldAll(it.jsonObject.descendants()) }
}

internal fun EventStream.untilIndexed(): JsonObject =
    generateSequence { nextState() }.first { it.flag("indexed") && it.version > 0 }
