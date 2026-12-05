package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.model.Diagnostic

/** What the `android` blocks of a project declare, merged over the scripts that configure it. */
internal data class AndroidConfig(
    val namespace: String?,
    val compileSdk: String?,
    val features: Set<String>,
    val buildTypes: List<String>,
    val dimensions: List<String>,
    val flavors: List<Flavor>,
    val hasComputedFlavors: Boolean,
    val buildConfigFields: Map<String, String>,
    val problems: List<Diagnostic>,
    val unresolvedSettings: Map<String, String> = emptyMap(),
)
