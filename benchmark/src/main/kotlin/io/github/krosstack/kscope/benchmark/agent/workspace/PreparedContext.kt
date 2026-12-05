package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.ContextRecord
import kotlinx.serialization.Serializable

@Serializable
internal class PreparedContext(val markdown: String?, val record: ContextRecord)
