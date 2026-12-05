package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.agentJson
import io.github.krosstack.kscope.context.TokenEstimators
import io.github.krosstack.kscope.model.context.TokenizerId
import kotlinx.serialization.encodeToString
import java.nio.file.Files
import java.nio.file.Path

internal object PreparationWorker {
    @JvmStatic
    fun main(args: Array<String>) {
        val input = agentJson.decodeFromString<PreparationInput>(Files.readString(Path.of(args.single())))
        val contexts = ContextPreparer(input.budget, TokenEstimators.create(TokenizerId(input.estimator)))
        val result = WorkspacePreparation(WorkspaceFactory(), contexts).prepareHere(input)
        Files.writeString(Path.of(input.runRoot).resolve(WorkspacePreparation.RESULT), agentJson.encodeToString(result))
    }
}
