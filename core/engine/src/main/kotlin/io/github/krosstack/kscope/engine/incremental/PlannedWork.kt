package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.pipeline.PlannedUnit
import io.github.krosstack.kscope.spi.AnalysisUnit

internal class PlannedWork(val unit: PlannedUnit, val analysis: AnalysisUnit)
