package io.github.krosstack.kscope.analyzer.android.viewbinding

import io.github.krosstack.kscope.model.SourceSet

internal class ReadLayoutFile(
    val sourceSet: SourceSet,
    val name: String,
    val layout: ReadLayout,
    val qualifiers: String?,
)
