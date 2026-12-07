package io.github.krosstack.kscope.spi.containment

import java.io.IOException
import java.nio.file.Path

/**
 * The rule for touching files below a root that may hold links: only the real path counts, and it must stay inside the
 * real path of the root. A path that does not exist, cannot be resolved or leaves the root is not contained.
 */
public object ContainedPaths {
    /** The real path of [path] when it exists and lies inside the real path of [root], otherwise null. */
    public fun realWithin(root: Path, path: Path): Path? = try {
        path.toRealPath().takeIf { it.startsWith(root.toRealPath()) }
    } catch (_: IOException) {
        null
    }

    /**
     * Whether [path] lies lexically inside [root] and no component below the root is a link or a junction, so that
     * writing or deleting at [path] touches that very location and no other.
     */
    public fun isLinkFree(root: Path, path: Path): Boolean {
        val base = root.toAbsolutePath().normalize()
        val candidate = path.toAbsolutePath().normalize()
        if (!candidate.startsWith(base)) return false
        return try {
            candidate.toRealPath() == base.toRealPath().resolve(base.relativize(candidate))
        } catch (_: IOException) {
            false
        }
    }
}
