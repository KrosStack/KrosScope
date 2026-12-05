package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogLookup
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogReference

/** What a dependency notation turned out to be. */
internal sealed interface Notation {
    class Project(val path: String) : Notation

    /** A library: its `group:name`, its version if the notation gives one, and the catalog entry it came from. */
    class Library(val module: String, val version: String?, val reference: CatalogReference?, val heuristic: Boolean) :
        Notation

    class Bundle(val reference: CatalogReference, val members: List<Library>, val heuristic: Boolean) : Notation

    /** A catalog alias that names no entry. */
    class MissingAlias(val missing: CatalogLookup.Missing, val expression: String) : Notation

    /** The files of `files(...)` or `fileTree(...)` whose paths could be read. */
    class Files(val files: List<DeclaredFile>) : Notation

    /** A notation that is well formed but names no module, such as `gradleApi()`. */
    data object Ignored : Notation

    class Unknown(val expression: String) : Notation
}
