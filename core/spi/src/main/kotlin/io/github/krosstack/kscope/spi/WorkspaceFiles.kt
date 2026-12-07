package io.github.krosstack.kscope.spi

import io.github.krosstack.kscope.model.ArtifactRef
import java.nio.file.Files
import java.nio.file.Path

/** Read-only content access handed to capabilities; implemented by the engine. */
public interface WorkspaceFiles {
    public fun read(ref: ArtifactRef): ByteArray

    /**
     * Reads at most [maxBytes] bytes, stopping at EOF if shorter. A full prefix does not prove EOF. The default
     * streams from [absolutePath], preserving its access checks; virtual content implementations must override this.
     * Never reads the whole file before applying the bound. I/O failures propagate as [java.io.IOException].
     */
    public fun readPrefix(ref: ArtifactRef, maxBytes: Int): ByteArray {
        require(maxBytes >= 0) { "The byte limit must be nonnegative" }
        return Files.newInputStream(absolutePath(ref)).use { it.readNBytes(maxBytes) }
    }

    /** Resolves content for streaming reads or external tools; the result is never stored in facts. */
    public fun absolutePath(ref: ArtifactRef): Path
}
