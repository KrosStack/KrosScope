package io.github.krosstack.kscope.benchmark.agent.telemetry

internal class KnownPaths(private val knownFiles: Set<String>, root: String?) {
    private val root = root?.let(::spelled)

    fun aliasOf(path: String): String? {
        val known = knownFiles.filter { path.endsWith("/$it") }.maxByOrNull { it.length } ?: return null
        val prefix = spelled(path.removeSuffix("/$known"))
        return known.takeIf { root != null && isAliasOfRoot(prefix, root) }
    }

    private fun isAliasOfRoot(prefix: String, workspace: String): Boolean =
        prefix.equals(workspace, ignoreCase = workspace.getOrNull(1) == ':' || workspace.startsWith("//"))

    private companion object {
        val POSIX_DRIVE = Regex("^/([A-Za-z])/")

        fun spelled(path: String): String = POSIX_DRIVE.replace(path) { "${it.groupValues[1]}:/" }
    }
}
