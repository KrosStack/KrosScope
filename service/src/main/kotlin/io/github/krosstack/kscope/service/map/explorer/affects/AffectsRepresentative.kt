package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.retrieval.ImpactEntry

internal fun List<ImpactEntry>.representativeAffectsEntry(): ImpactEntry? = minWithOrNull(
    compareBy<ImpactEntry> { Certainty.valueOf(it.certainty.uppercase()).ordinal }.thenBy { it.distance },
)
