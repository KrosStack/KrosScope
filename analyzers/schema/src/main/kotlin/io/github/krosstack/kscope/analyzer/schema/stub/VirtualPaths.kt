package io.github.krosstack.kscope.analyzer.schema.stub

/** The names of synthetic sources made from the paths of the files that they stand for. */
internal object VirtualPaths {
    /**
     * The path as one file name. A slash becomes an underscore, so no two paths share a name: an underscore and the
     * escape character `~` are escaped themselves.
     */
    fun flat(path: String): String = path.replace("~", "~~").replace("_", "~u").replace('/', '_')
}
