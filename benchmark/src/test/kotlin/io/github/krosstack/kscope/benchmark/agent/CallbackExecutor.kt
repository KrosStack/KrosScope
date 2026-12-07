package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.AgentExecutor
import io.github.krosstack.kscope.benchmark.agent.launch.AgentRequest
import io.github.krosstack.kscope.benchmark.agent.launch.AgentRun
import io.github.krosstack.kscope.benchmark.agent.launch.NoopExecutor
import io.github.krosstack.kscope.benchmark.agent.telemetry.ParseContext
import java.time.Duration

internal class CallbackExecutor(private val action: (AgentRequest) -> Unit) : AgentExecutor by NoopExecutor() {
    override fun execute(request: AgentRequest, context: ParseContext, timeout: Duration): AgentRun {
        action(request)
        return NoopExecutor().execute(request, context, timeout)
    }
}
