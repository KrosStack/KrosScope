package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.SyntheticSource

internal class RClassOutcome(val facts: List<Fact>, val source: SyntheticSource?)
