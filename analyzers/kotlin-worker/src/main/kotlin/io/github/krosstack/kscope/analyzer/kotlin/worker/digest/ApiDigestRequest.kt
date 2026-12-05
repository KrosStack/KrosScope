package io.github.krosstack.kscope.analyzer.kotlin.worker.digest

import com.intellij.psi.util.PsiTreeUtil
import io.github.krosstack.kscope.analyzer.kotlin.worker.ResponseWriter
import io.github.krosstack.kscope.analyzer.kotlin.worker.Sha256
import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.spi.worker.WorkerFile
import io.github.krosstack.kscope.spi.worker.WorkerRequest
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path

/**
 * Answers the sources of a request: with their API digest, or with none when the source has no digest. A source whose
 * content cannot be read, or is no longer the content that its hash names, gets no answer, so that it is asked about
 * again and no digest of other content is taken for its own.
 */
internal class ApiDigestRequest(private val writer: ResponseWriter) {
    fun answer(request: WorkerRequest.DigestApi) {
        ScriptParser().use { parser ->
            request.sources.forEach { source ->
                val outcome = digest(source, parser)
                if (outcome is DigestOutcome.Answered) {
                    writer.send(WorkerResponse.ApiDigest(request.requestId, source.ref, outcome.digest))
                }
            }
        }
        writer.send(WorkerResponse.Completed(request.requestId))
    }

    private fun digest(source: WorkerFile, parser: ScriptParser): DigestOutcome {
        val name = source.ref.path.value.substringAfterLast('/')
        val bytes = readBytes(source)?.takeIf { Sha256.hex(it) == source.contentHash.value }
        return when {
            bytes == null -> DigestOutcome.Unconfirmed
            !name.endsWith(EXTENSION, ignoreCase = true) -> DigestOutcome.Answered(null)
            else -> DigestOutcome.Answered(apiDigest(name, bytes, parser))
        }
    }

    private fun apiDigest(name: String, bytes: ByteArray, parser: ScriptParser): String? {
        val file = parser.parse(name.dropLast(EXTENSION.length) + EXTENSION, String(bytes, Charsets.UTF_8))
        return file.takeUnless { it.isScript() || PsiTreeUtil.hasErrorElements(it) }
            ?.let { Sha256.hex(ApiText().of(it).toByteArray(Charsets.UTF_8)) }
    }

    private fun readBytes(source: WorkerFile): ByteArray? = try {
        Files.readAllBytes(Path.of(source.absolutePath))
    } catch (_: IOException) {
        null
    } catch (_: InvalidPathException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private sealed interface DigestOutcome {
        data object Unconfirmed : DigestOutcome

        data class Answered(val digest: String?) : DigestOutcome
    }

    private companion object {
        const val EXTENSION = ".kt"
    }
}
