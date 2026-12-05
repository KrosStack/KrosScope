package io.github.krosstack.kscope.diagram.flow.name

/** A null parameterTypes denotes unknown or inapplicable parameters; an empty list denotes a zero-argument callable. */
public data class DeclarationName(
    public val name: String,
    public val owner: String?,
    public val home: String?,
    public val parameterTypes: List<String>?,
    public val receiver: String? = null,
) {
    public val displayName: String get() = listOfNotNull(receiver, name).joinToString(".")
}
