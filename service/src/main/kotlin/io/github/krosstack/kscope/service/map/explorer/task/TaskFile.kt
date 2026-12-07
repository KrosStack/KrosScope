package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.service.map.explorer.link.FilePlace

internal data class TaskFile(val place: FilePlace, val row: TaskRow, val isTest: Boolean)
