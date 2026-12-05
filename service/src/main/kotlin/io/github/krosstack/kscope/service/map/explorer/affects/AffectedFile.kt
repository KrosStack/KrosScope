package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.service.map.explorer.link.FilePlace

internal data class AffectedFile(val place: FilePlace, val row: AffectsRow, val distance: Int?, val isTest: Boolean)
