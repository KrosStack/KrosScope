package io.github.krosstack.kscope.analyzer.android.reading

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException

internal class UnreadableFiles(private val delegate: WorkspaceFiles, private val path: String) :
    WorkspaceFiles by delegate {
    private var readable = false

    override fun read(ref: ArtifactRef): ByteArray {
        if (!readable && ref.path.value == path) throw IOException("temporarily unavailable")
        return delegate.read(ref)
    }

    fun restore() {
        readable = true
    }
}
