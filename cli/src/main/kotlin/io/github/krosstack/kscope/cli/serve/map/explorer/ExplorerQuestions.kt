package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.serve.ServeServices
import io.github.krosstack.kscope.cli.serve.map.MapApi
import io.github.krosstack.kscope.cli.serve.map.MapHost
import io.github.krosstack.kscope.cli.serve.map.MapOutcome
import io.github.krosstack.kscope.cli.serve.map.MapResponse
import io.github.krosstack.kscope.cli.serve.map.MapSnapshot
import io.github.krosstack.kscope.service.NotIndexedException
import io.github.krosstack.kscope.service.WorkspacePathException
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.affects.explorerAffects
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.task.MAX_TASK_CHARACTERS
import io.github.krosstack.kscope.service.map.explorer.task.explorerTasks

/** Runs explorer engine questions on the serve thread with a bounded wait. */
internal class ExplorerQuestions(private val host: MapHost) {
    fun answer(route: String, query: Map<String, String>): MapResponse? = when (route) {
        "affects" -> affects(query)
        "tasks" -> tasks(query)
        else -> null
    }

    private fun affects(query: Map<String, String>): MapResponse = question { services, map ->
        query["node"]?.let { node ->
            services.use { it.explorerAffects(map, node, query["symbol"], limit(query)) }
        }?.let { MapJson.encode(it) }
    }

    private fun tasks(query: Map<String, String>): MapResponse {
        val text = query["q"]
        return when {
            text.isNullOrBlank() -> bad("Name a task with text.")

            text.length > MAX_TASK_CHARACTERS ->
                bad("A task is at most ${MAX_TASK_CHARACTERS} characters.")

            else -> question { services, map ->
                MapJson.encode(services.use { it.explorerTasks(map, text, limit(query)) })
            }
        }
    }

    private fun limit(query: Map<String, String>): RowLimit = if (query["all"] == "1") RowLimit.ALL else RowLimit.FIRST

    private fun question(render: (ServeServices, WorkspaceMap) -> String?): MapResponse = when (
        val outcome = host.run(QUESTION_TIMEOUT_MILLIS) { services ->
            val snapshot = host.refresh(services)
            snapshot to render(services, snapshot.map)
        }
    ) {
        is MapOutcome.Done -> encode(outcome.value.first, outcome.value.second)
        is MapOutcome.Failed -> failed(outcome.failure)
        MapOutcome.TimedOut -> MapResponse.failure(UNAVAILABLE, "Service Unavailable", "The index is busy; try again.")
    }

    private fun encode(snapshot: MapSnapshot, body: String?): MapResponse = body?.let {
        MapResponse.json(
            it.toByteArray(Charsets.UTF_8),
            mapOf(MapApi.VERSION_HEADER to snapshot.version.toString()),
        )
    } ?: MapResponse.failure(NOT_FOUND, "Not Found", "The map has no such node.")

    private fun failed(failure: Throwable): MapResponse = when (failure) {
        is NotIndexedException ->
            MapResponse.failure(CONFLICT, "Conflict", "The workspace has no index. Run `kscope scan` first.")

        is WorkspacePathException -> bad(failure.message ?: "The path does not name a file of the workspace.")

        else -> MapResponse.failure(SERVER_ERROR, "Internal Server Error", "The request failed.")
    }

    private fun bad(message: String): MapResponse = MapResponse.failure(BAD_REQUEST, "Bad Request", message)

    private companion object {
        const val QUESTION_TIMEOUT_MILLIS = 30_000L
        const val BAD_REQUEST = 400
        const val NOT_FOUND = 404
        const val CONFLICT = 409
        const val SERVER_ERROR = 500
        const val UNAVAILABLE = 503
    }
}
