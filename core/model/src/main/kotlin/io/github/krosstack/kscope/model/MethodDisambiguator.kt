package io.github.krosstack.kscope.model

/** A declared parameter type as written in source: its simple name, without type arguments or nullability marks. */
public data class DeclaredParameterType(public val simpleName: String, public val isVararg: Boolean = false)

/**
 * Builds the disambiguator of a [DescriptorSegment.Method] from syntax alone, so that producers that only parse and
 * producers that resolve agree on identity. An extension receiver comes first as `this:<Type>`, a vararg parameter is
 * written `vararg:<Type>` and function types are written [FUNCTION_TYPE].
 *
 * Parentheses, which a segment cannot hold but an escaped Kotlin name may, are written as `%28` and `%29`, and `%`
 * itself as `%25`. A comma inside a type name is written as `%2C` so it cannot separate parameters.
 *
 * An extension property is identified like a method that takes only its receiver, `name(this:Receiver).`, because
 * extension properties with the same name may exist on different receivers.
 */
public object MethodDisambiguator {
    public const val FUNCTION_TYPE: String = "Function"

    private const val RECEIVER_PREFIX = "this:"
    private const val VARARG_PREFIX = "vararg:"

    public fun render(receiver: String?, parameters: List<DeclaredParameterType>): String {
        val receiverPart = listOfNotNull(receiver?.let { RECEIVER_PREFIX + encoded(it) })
        val parameterParts = parameters.map { (if (it.isVararg) VARARG_PREFIX else "") + encoded(it.simpleName) }
        return (receiverPart + parameterParts).joinToString(",")
    }

    private fun encoded(typeName: String): String = typeName.replace("%", "%25")
        .replace("(", "%28").replace(")", "%29").replace(",", "%2C")
}
