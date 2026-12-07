package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.explorer.ExplorerApi

internal class MapApi(host: MapHost) {
    private val explorer = ExplorerApi(host)

    fun answer(route: String, query: Map<String, String>): MapResponse = when (route) {
        "events" -> MapResponse.Events
        else -> explorer.answer(route, query)
    }

    companion object {
        const val VERSION_HEADER = "X-Map-Version"
    }
}
