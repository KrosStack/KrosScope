package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.KotlinTokenizer
import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken

internal data class ConfigObjectReading(val tokens: List<SourceToken>, val lookup: ConfigObjectLookup)

/**
 * An exported identifier is read only by the strict reading of a complete constant script and its JavaScript tokens.
 * Every other script uses the original tokens: a config object declared before the export and not exported as an
 * object literal is computed.
 */
internal class ConfigObjectReader(private val text: String) {
    fun read(): ConfigObjectReading {
        val script = ConfigScriptTokenizer(text).read()
        val strict = if (script.complete) ConstantConfigParser(script.tokens, text).lookup() else null
        if (strict is ConfigObjectLookup.Found) return ConfigObjectReading(script.tokens, strict)
        val original = KotlinTokenizer(text).tokens()
        return ConfigObjectReading(original, ConfigObjectLocator(original).lookup())
    }
}
