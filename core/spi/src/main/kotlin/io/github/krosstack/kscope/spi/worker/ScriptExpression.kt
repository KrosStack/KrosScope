package io.github.krosstack.kscope.spi.worker

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Syntax established by the script's DSL parser, never by scanning expression text. Unknown includes operators and
 * unsupported syntax. An old outline without structural evidence is unknown unless it carries a complete literal.
 */
@Serializable
public sealed interface ScriptExpression {
    @Serializable
    @SerialName("literal")
    public data class Literal(
        public val value: String,
        public val kind: ScriptLiteralKind = ScriptLiteralKind.STRING,
    ) : ScriptExpression

    @Serializable
    @SerialName("access")
    public data class Access(public val name: String, public val receiver: ScriptExpression? = null) : ScriptExpression

    @Serializable
    @SerialName("call")
    public data class Call(public val call: ScriptCall, public val receiver: ScriptExpression? = null) :
        ScriptExpression

    @Serializable
    @SerialName("sequence")
    public data class Sequence(public val values: List<ScriptExpression>) : ScriptExpression

    @Serializable
    @SerialName("mapping")
    public data class Mapping(public val entries: List<ScriptArgument>) : ScriptExpression

    @Serializable
    @SerialName("entry")
    public data class Entry(public val key: ScriptExpression, public val value: ScriptExpression) : ScriptExpression

    @Serializable
    @SerialName("template")
    public data class Template(public val parts: List<ScriptExpression>) : ScriptExpression

    @Serializable
    @SerialName("unknown")
    public data object Unknown : ScriptExpression
}

@Serializable
public enum class ScriptLiteralKind {
    STRING,
    NUMBER,
    BOOLEAN,
}
