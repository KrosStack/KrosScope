package io.github.krosstack.kscope.spi.jvm

/**
 * Default-value facts for annotated Kotlin functions and constructors, aligned with method-disambiguator slots.
 * Each slot is `1` for a declared default or `0` for a required parameter; an extension receiver is always `0`.
 * Missing, malformed and `unresolved` attributes establish no defaults. An empty string establishes zero slots.
 * Producers read parsed parameters, independently of the human-readable signature header.
 * A required slot is established only by reading the declaration that owns its defaults. Inherited defaults stay
 * `unresolved` unless the owning declaration is resolved and read.
 */
public object JvmOverloadParameters {
    public const val DEFAULTS_ATTRIBUTE: String = "kotlin.parameter-defaults"
    private const val UNRESOLVED = "unresolved"
    private val annotations = setOf("JvmOverloads", "kotlin.jvm.JvmOverloads")

    public fun isAnnotated(attributes: Map<String, String>): Boolean =
        attributes["annotations"].orEmpty().split(' ').any { it in annotations }

    public fun attributesOf(defaults: List<Boolean>?): Map<String, String> = mapOf(
        DEFAULTS_ATTRIBUTE to (defaults?.joinToString("") { if (it) "1" else "0" } ?: UNRESOLVED),
    )

    public fun read(attributes: Map<String, String>): List<Boolean>? = attributes[DEFAULTS_ATTRIBUTE]
        ?.takeIf { value -> value.all { it == '0' || it == '1' } }?.map { it == '1' }
}
