package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import kotlinx.serialization.json.Json

public object FlowJson {
    private val json = Json { prettyPrint = true }

    public fun render(flow: Flow): String = json.encodeToString(Flow.serializer(), flow) + "\n"
}
