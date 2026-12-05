package io.github.krosstack.kscope.analyzer.android.modules

import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.SourceSetId

/** A dependency of one module on another, and the source set whose configuration declared it, if known. */
internal class ModuleEdge(val from: ModuleId, val to: ModuleId, val declaredIn: SourceSetId?)
