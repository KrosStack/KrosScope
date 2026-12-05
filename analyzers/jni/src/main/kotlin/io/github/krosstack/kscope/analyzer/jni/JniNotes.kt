package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ReasonCode

/**
 * The notes that the producers of this module leave for a file they could not make symbols of. An unreadable file is
 * an error, so that the engine runs its unit again at the next update instead of keeping the empty result.
 */
internal object JniNotes {
    fun moduleUnknown(artifact: Artifact): Fact =
        note(artifact, DiagnosticSeverity.INFO, "module-unknown", "no module contains it")

    fun unreadable(artifact: Artifact): Fact =
        note(artifact, DiagnosticSeverity.ERROR, "unreadable", "it could not be read")

    fun unparsable(artifact: Artifact, problem: String): Fact =
        note(artifact, DiagnosticSeverity.WARNING, "unparsable", "it could not be parsed: $problem")

    private fun note(artifact: Artifact, severity: DiagnosticSeverity, code: String, message: String) =
        Fact.OfDiagnostic(
            Diagnostic(severity, ReasonCode("jni.$code"), "${artifact.ref.path.value}: $message.", null),
        )
}
