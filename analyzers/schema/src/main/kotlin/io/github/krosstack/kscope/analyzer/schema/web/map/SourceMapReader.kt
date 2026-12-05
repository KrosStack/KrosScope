package io.github.krosstack.kscope.analyzer.schema.web.map

import io.github.krosstack.kscope.analyzer.schema.document.DocMapping
import io.github.krosstack.kscope.analyzer.schema.document.DocScalar
import io.github.krosstack.kscope.analyzer.schema.document.DocSequence
import io.github.krosstack.kscope.analyzer.schema.document.FlowReader

/**
 * Reads a source map of version 3. Text that is no JSON object with a list of `sources` has no value. A map that is cut
 * short has the sources that were read, except the last, which may be cut in the middle of its name.
 */
internal object SourceMapReader {
    fun read(text: String): SourceMap? {
        val body = SourceMapText.bodyOf(text)
        val map = FlowReader(body, 0).read() as? DocMapping
        val sources = map?.entry("sources")?.value as? DocSequence
        if (map == null || !isSupportedVersion(map, body) || sources == null) return null
        return SourceMap(
            file = map.text("file")?.takeIf { it.isNotEmpty() },
            sourceRoot = map.text("sourceRoot").orEmpty(),
            sources = sources.items.mapNotNull { (it as? DocScalar)?.text }.let {
                if (isClosed(sources, body)) it else it.dropLast(1)
            },
        )
    }

    private fun isSupportedVersion(map: DocMapping, body: String): Boolean {
        val version = map.entry("version")?.value as? DocScalar
        return version?.text == "3" && body.getOrNull(version.span.start - 1) !in setOf('"', '\'')
    }

    private fun isClosed(sources: DocSequence, body: String): Boolean {
        val closing = sources.span.end - 1
        val lastItemEnd = sources.items.lastOrNull()?.span?.end ?: 0
        return body.getOrNull(closing) == ']' && lastItemEnd <= closing
    }
}
