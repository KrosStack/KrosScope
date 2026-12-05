package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.retrieval.ImpactEntry

internal data class AffectedModule(val module: Module, val entries: List<ImpactEntry>, val isTest: Boolean)
