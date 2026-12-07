package io.github.krosstack.kscope.engine.discovery.roots

import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.spi.ArtifactCandidate
import io.github.krosstack.kscope.spi.ArtifactDetector
import io.github.krosstack.kscope.spi.OutputRoot
import io.github.krosstack.kscope.spi.OutputRootRequest

internal class RecordingOutputDetector : ArtifactDetector {
    override val id: String = "test.recording-outputs"
    val classified = mutableListOf<String>()
    var declarationsRead = 0
        private set
    private val delegate = OutputsFileDetector()

    override fun detect(candidate: ArtifactCandidate): ArtifactType? {
        classified += candidate.path.value
        return delegate.detect(candidate)
    }

    override fun outputRoots(request: OutputRootRequest): List<OutputRoot> {
        declarationsRead++
        return delegate.outputRoots(request)
    }
}
