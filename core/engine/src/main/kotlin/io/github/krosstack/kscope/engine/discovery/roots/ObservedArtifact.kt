package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.model.Artifact
import java.nio.file.attribute.BasicFileAttributes

internal class ObservedArtifact(private val attributes: BasicFileAttributes, val artifact: Artifact) {
    fun matches(current: BasicFileAttributes): Boolean = attributes.size() == current.size() &&
        attributes.lastModifiedTime() == current.lastModifiedTime() &&
        attributes.creationTime() == current.creationTime() && attributes.fileKey() == current.fileKey()
}
