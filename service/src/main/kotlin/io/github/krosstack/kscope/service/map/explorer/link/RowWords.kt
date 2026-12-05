package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.relation.relationCount

internal fun moreRows(count: Int): String? = if (count > 0) "+${countNumber(count)} more" else null

internal fun countNumber(count: Int): String = relationCount(count, "row").substringBefore(' ')
