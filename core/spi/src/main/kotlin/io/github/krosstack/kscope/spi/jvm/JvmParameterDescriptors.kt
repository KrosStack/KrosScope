package io.github.krosstack.kscope.spi.jvm

/**
 * Resolved JVM parameter descriptors in declaration order, enclosed in parentheses without a return type.
 * Missing, malformed and `unresolved` attributes establish no parameter types. Only a resolving producer may
 * write descriptors; syntax producers write `unresolved`, including for methods without parameters.
 */
public object JvmParameterDescriptors {
    public const val ATTRIBUTE: String = "jvm.parameter-descriptors"
    private const val UNRESOLVED = "unresolved"
    private val parameter = Regex("\\[*(?:[BCDFIJSZ]|L(?:[^.;\\[/]+/)*[^.;\\[/]+;)")

    public fun attributesOf(descriptors: List<String?>?): Map<String, String> {
        val value = if (descriptors == null || descriptors.any { it == null }) {
            UNRESOLVED
        } else {
            descriptors.joinToString("", "(", ")")
        }
        return mapOf(ATTRIBUTE to value)
    }

    public fun read(attributes: Map<String, String>): List<String>? {
        val value = attributes[ATTRIBUTE]?.takeIf { it.startsWith('(') && it.endsWith(')') } ?: return null
        val body = value.substring(1, value.lastIndex)
        val descriptors = parameter.findAll(body).map { it.value }.toList()
        return descriptors.takeIf { it.joinToString("") == body }
    }
}
