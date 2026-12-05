package io.github.krosstack.kscope.benchmark.agent.report

import kotlinx.serialization.Serializable

@Serializable
internal data class TaskStats(val taskId: String, val title: String, val cells: List<CellStats>)
