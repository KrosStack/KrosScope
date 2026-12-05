package io.github.krosstack.kscope.analyzer.schema.openapi

/** Decodes the segment of a JSON Pointer in a reference: `~1` is a slash and `~0` a tilde. */
internal object OpenApiPointers {
    fun decode(segment: String): String = segment.replace("~1", "/").replace("~0", "~")
}
