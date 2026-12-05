package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.serve.map.MapApi
import io.github.krosstack.kscope.cli.serve.map.MapHost
import io.github.krosstack.kscope.cli.serve.map.MapOutcome
import io.github.krosstack.kscope.cli.serve.map.MapResponse
import io.github.krosstack.kscope.cli.serve.map.MapSnapshot
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlow
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlowWithState
import io.github.krosstack.kscope.service.map.explorer.hierarchy.explorerHierarchy
import io.github.krosstack.kscope.service.map.explorer.inside.explorerInside
import io.github.krosstack.kscope.service.map.explorer.inside.pair.explorerInsidePair
import io.github.krosstack.kscope.service.map.explorer.key.explorerKey
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.search.explorerSearch
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses

internal class ExplorerApi(private val host: MapHost) {
    private val questions = ExplorerQuestions(host)

    fun answer(route: String, query: Map<String, String>): MapResponse = when (route) {
        "tree" -> snapshot { MapJson.encode(it.explorerTree()) }
        "select" -> select(query["node"], query["symbol"])
        "search" -> snapshot { MapJson.encode(it.explorerSearch(query["q"].orEmpty(), rowLimit(query))) }
        "key" -> snapshot { MapJson.encode(it.explorerKey()) }
        "uses" -> uses(query)
        "hierarchy" -> hierarchy(query)
        "inside" -> inside(query)
        "inside/pair" -> insidePair(query)
        else -> picture(route, query)
    }

    private fun picture(route: String, query: Map<String, String>): MapResponse = when (route) {
        "flow" -> flow(query)

        "sequence" -> snapshot { map ->
            query["node"]?.let { map.explorerSequence(it, query["symbol"]) }?.let { MapJson.encode(it) }
        }

        else -> questions.answer(route, query) ?: MapResponse.error(NOT_FOUND, "Not Found")
    }

    private fun select(node: String?, symbol: String?): MapResponse = snapshot { map ->
        node?.let { map.explorerSelection(it, symbol) }?.let { MapJson.encode(it) }
    }

    private fun uses(query: Map<String, String>): MapResponse = snapshot { map ->
        query["node"]?.let { map.explorerUses(it, query["symbol"], rowLimit(query)) }?.let { MapJson.encode(it) }
    }

    private fun hierarchy(query: Map<String, String>): MapResponse = snapshot { map ->
        query["symbol"]?.let { map.explorerHierarchy(it, rowLimit(query)) }?.let { MapJson.encode(it) }
    }

    private fun flow(query: Map<String, String>): MapResponse = snapshot { map ->
        val answer = query["node"]?.let { node ->
            if (query["state"] == "1") {
                map.explorerFlowWithState(node, query["symbol"])
            } else {
                map.explorerFlow(node, query["symbol"])
            }
        }
        answer?.let { MapJson.encode(it) }
    }

    private fun inside(query: Map<String, String>): MapResponse = snapshot { map ->
        query["node"]?.let { map.explorerInside(it, rowLimit(query)) }?.let { MapJson.encode(it) }
    }

    private fun insidePair(query: Map<String, String>): MapResponse = snapshot { map ->
        val node = query["node"]
        val from = query["from"]
        val to = query["to"]
        if (node != null && from != null && to != null) {
            map.explorerInsidePair(node, from, to, rowLimit(query))?.let { MapJson.encode(it) }
        } else {
            null
        }
    }

    private fun rowLimit(query: Map<String, String>): RowLimit =
        if (query["all"] == "1") RowLimit.ALL else RowLimit.FIRST

    private fun snapshot(render: (WorkspaceMap) -> String?): MapResponse = when (
        val outcome = host.snapshot(SNAPSHOT_TIMEOUT_MILLIS)
    ) {
        is MapOutcome.Done -> encode(outcome.value, render)
        is MapOutcome.Failed -> MapResponse.failure(SERVER_ERROR, "Internal Server Error", "The request failed.")
        MapOutcome.TimedOut -> MapResponse.failure(UNAVAILABLE, "Service Unavailable", "The index is busy; try again.")
    }

    private fun encode(snapshot: MapSnapshot, render: (WorkspaceMap) -> String?): MapResponse {
        val body = runCatching { render(snapshot.map) }.getOrElse {
            return MapResponse.failure(SERVER_ERROR, "Internal Server Error", "The request failed.")
        }
        return body?.let {
            MapResponse.json(
                it.toByteArray(Charsets.UTF_8),
                mapOf(MapApi.VERSION_HEADER to snapshot.version.toString()),
            )
        } ?: MapResponse.failure(NOT_FOUND, "Not Found", "The map has no such node.")
    }

    private companion object {
        const val NOT_FOUND = 404
        const val SERVER_ERROR = 500
        const val UNAVAILABLE = 503
        const val SNAPSHOT_TIMEOUT_MILLIS = 60_000L
    }
}
