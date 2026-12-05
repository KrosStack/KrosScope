package io.github.krosstack.kscope.analyzer.schema.sqldelight.synthesis

import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.SyntheticSource

/** The stubs of one module and the facts about the symbols they declare. */
internal class ModuleStubs(val sources: List<SyntheticSource>, val facts: List<Fact>)
