package io.github.krosstack.kscope.engine.hashing

import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.SourceSet

private const val FORMAT = "engine-variant-scopes:2"

internal fun variantScopeFingerprint(input: Fingerprint, sourceSets: List<SourceSet>): Fingerprint =
    if (sourceSets.any { it.variants.isNotEmpty() }) fingerprintOf(FORMAT, input.value) else input
