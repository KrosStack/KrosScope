package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.spi.search.SearchHit
import io.github.krosstack.kscope.spi.search.SearchIndex
import io.github.krosstack.kscope.spi.search.SearchQuery
import io.github.krosstack.kscope.spi.search.SearchScope

internal object ImpactSearch : SearchIndex {
    override fun search(query: SearchQuery): List<SearchHit> = error("Impact must resolve its selection directly.")

    override fun vocabularyContains(term: String, scope: SearchScope): Boolean =
        error("Impact must resolve its selection directly.")

    override fun vocabularyWithPrefix(prefix: String, scope: SearchScope, limit: Int): List<String> =
        error("Impact must resolve its selection directly.")

    override fun documentFrequency(term: String, scope: SearchScope): Int =
        error("Impact must resolve its selection directly.")
}
