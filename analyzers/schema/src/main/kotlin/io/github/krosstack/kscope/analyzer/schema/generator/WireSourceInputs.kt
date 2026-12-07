package io.github.krosstack.kscope.analyzer.schema.generator

import io.github.krosstack.kscope.analyzer.schema.Placement
import io.github.krosstack.kscope.analyzer.schema.generator.script.BuildScriptReader
import io.github.krosstack.kscope.analyzer.schema.generator.script.InputKind
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.spi.ProduceRequest
import java.io.IOException

internal class WireSourceInputs(private val request: ProduceRequest) {
    private val services = GeneratorServices(request)
    private val inputs by lazy { services.scripts.flatMap(::inputsOf).groupBy({ it.first }, { it.second }) }

    fun of(module: ModuleId): List<Artifact> = inputs[module].orEmpty().distinctBy { it.ref }

    private fun inputsOf(script: Artifact): List<Pair<ModuleId, Artifact>> {
        val module = Placement.of(script, request.model)?.module
        val text = textOf(script)
        return if (module == null || text == null) {
            emptyList()
        } else {
            BuildScriptReader(text).inputs().filter { it.kind == InputKind.WIRE_SOURCE_PATH }.flatMap { input ->
                services.resolver.targetsOf(input, script, module).map { module.id to it.artifact }
            }
        }
    }

    private fun textOf(script: Artifact): String? = try {
        request.files.read(script.ref).toString(Charsets.UTF_8)
    } catch (_: IOException) {
        null
    }
}
