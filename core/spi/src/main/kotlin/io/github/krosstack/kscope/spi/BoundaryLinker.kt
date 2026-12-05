package io.github.krosstack.kscope.spi

import io.github.krosstack.kscope.spi.graph.GraphReader

public interface BoundaryLinker {
    public val descriptor: ProducerDescriptor

    /**
     * The namespaces of symbolic references that this linker answers. For each reference in them, [link] emits exactly
     * one relationship built with `SymbolicReference.answeredBy`, so that the engine can account for every reference.
     * A namespace belongs to one linker.
     */
    public val namespaces: Set<String> get() = emptySet()

    /**
     * The producer ids whose facts [link] reads, including structure and relationships. A nonempty set promises that
     * changes to other producers' facts cannot change the output, except for registered build model providers.
     * The facts of registered build model providers always count as inputs and need not be named.
     * Empty keeps workspace-wide invalidation. The set may name linkers that run before this one; naming one that runs
     * after it fails the scan.
     */
    public val inputProducers: Set<String> get() = emptySet()

    public fun link(graph: GraphReader, sink: FactSink)
}
