package io.github.krosstack.kscope.engine

import io.github.krosstack.kscope.engine.incremental.ApiDigestCache
import io.github.krosstack.kscope.engine.incremental.StoreContent
import io.github.krosstack.kscope.engine.incremental.SyntheticSourceCache
import io.github.krosstack.kscope.engine.incremental.VerifyComparator
import io.github.krosstack.kscope.engine.pipeline.ScanContext
import io.github.krosstack.kscope.engine.pipeline.ScanPipeline
import io.github.krosstack.kscope.spi.graph.GraphStore
import java.nio.file.Files

/** A scan from scratch into a throwaway store, to check an incrementally updated store against. */
internal class VerifyRun(private val context: ScanContext) {
    fun compareWith(incremental: GraphStore): VerifyReport {
        val directory = Files.createTempDirectory("kscope-verify")
        try {
            val rebuilt = IndexStore.open(IndexFiles(directory)).store.use { fresh ->
                ScanPipeline(context.forVerification(), fresh, SyntheticSourceCache(null), ApiDigestCache(null)).run()
                StoreContent(fresh.batches(), fresh.searchDocuments())
            }
            return VerifyComparator.compare(StoreContent(incremental.batches(), incremental.searchDocuments()), rebuilt)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
