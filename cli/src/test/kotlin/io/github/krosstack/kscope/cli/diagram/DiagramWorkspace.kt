package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.testing.CliktCommandTestResult
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscopeWith
import io.github.krosstack.kscope.cli.writeFile
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Path

/**
 * A scanned workspace of the modules `:app` and `:lib`, where `:app` uses `:lib`. The simple name `Lib` names two
 * classes, `Greeter` and `salute` name one each, `total` names a property and `FAST` an enum entry.
 */
internal fun <T> inDiagramWorkspace(level: String? = null, block: (Path) -> T): T = inWorkspace { root ->
    writeFile(root, "settings.gradle.kts", "include(\":app\", \":lib\")\n")
    writeFile(root, "app/build.gradle.kts", "dependencies {\n    implementation(project(\":lib\"))\n}\n")
    writeFile(
        root,
        "lib/src/main/kotlin/Greeter.kt",
        "package hello\n\nclass Greeter {\n    fun salute(name: String): String = \"Hello, \$name\"\n}\n\n" +
            "class Counter {\n    val total: Int = 0\n}\n\nfun unused(value: Int): Int = value\n\n" +
            "enum class Mode { FAST }\n",
    )
    writeFile(root, "lib/src/main/kotlin/Another.kt", "package other\n\nclass Lib\n")
    writeFile(
        root,
        "app/src/main/kotlin/Main.kt",
        "package app\n\nimport hello.Greeter\n\nclass Main {\n    private val greeter = Greeter()\n\n" +
            "    fun run(): String = next()\n    fun next(): String = last()\n" +
            "    fun last(): String = greeter.salute(\"world\")\n}\n",
    )
    val scan = listOf("scan", "--workspace", root.toString()) +
        if (level == null) emptyList() else listOf("--level", level)
    check(runKscopeWith(scan).statusCode == 0) { "the workspace did not scan" }
    block(root)
}

internal fun diagramArguments(root: Path, arguments: List<String>): List<String> =
    listOf("diagram") + arguments + listOf("--workspace", root.toString(), "--quiet")

internal fun runDiagram(root: Path, arguments: List<String>): CliktCommandTestResult =
    runKscopeWith(diagramArguments(root, arguments))

internal fun runDiagram(root: Path, vararg arguments: String): CliktCommandTestResult =
    runDiagram(root, arguments.toList())

internal fun diagramNodes(diagram: JsonObject): List<JsonObject> =
    diagram.getValue("nodes").jsonArray.map { it.jsonObject }

internal fun selectedBox(flow: JsonObject): JsonObject =
    flow.getValue("boxes").jsonArray.map { it.jsonObject }.single { it["isSelected"]?.jsonPrimitive?.boolean == true }

internal fun labelOf(node: JsonObject): String = node.getValue("label").jsonPrimitive.content
