package io.github.krosstack.kscope.engine.scope

/**
 * Applies a [ScanScope] to the paths of one checkout. The patterns are relative to the workspace root, so a path of
 * a checkout that lies below it at [directory] is matched with that directory in front.
 */
internal class ScopeFilter(scope: ScanScope, private val directory: String = "") {
    private val include = scope.include.map(::ScanPattern)
    private val exclude = scope.exclude.map(::ScanPattern)
    private val generated = scope.generated.map(::ScanPattern)

    /**
     * Whether a scan reads [path]. A file outside the included paths is still read when [isBuildFile] says that the
     * build model needs it, unless an exclude pattern names it.
     */
    fun admits(path: String, isBuildFile: (String) -> Boolean): Boolean {
        val workspacePath = workspacePath(path)
        if (exclude.any { it.matches(workspacePath) }) return false
        return include.isEmpty() || include.any { it.matches(workspacePath) } || isBuildFile(path)
    }

    fun marksGenerated(path: String): Boolean = workspacePath(path).let { workspacePath ->
        generated.any { it.matches(workspacePath) }
    }

    fun workspacePath(path: String): String = if (directory.isEmpty()) path else "$directory/$path"
}
