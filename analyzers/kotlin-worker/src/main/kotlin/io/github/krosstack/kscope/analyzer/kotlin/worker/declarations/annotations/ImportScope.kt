package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.annotations

/** The explicit and on-demand imports of a file, which decide what a short annotation name stands for. */
internal class ImportScope(val explicit: Map<String, String>, val onDemandPackages: List<String>)
