package io.github.krosstack.kscope.engine.pipeline.batches

import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.spi.graph.GraphStore
import io.github.krosstack.kscope.spi.graph.StoredUnitErrors

internal class BatchReadCounter(private val backing: GraphStore) : GraphStore by backing {
    var batchReads = 0
        private set
    var fullReads = 0
        private set
    var errorReads = 0
        private set

    override fun unitErrors(): List<StoredUnitErrors> {
        errorReads++
        return backing.unitErrors()
    }

    override fun batch(producer: ProducerRef, owner: OwnershipUnit): FactBatch? {
        batchReads++
        return backing.batch(producer, owner)
    }

    override fun batches(): List<FactBatch> {
        fullReads++
        return backing.batches()
    }
}
