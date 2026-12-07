package io.github.krosstack.kscope.analyzer.android.xml

internal class XmlNode(
    val namespace: String?,
    val name: String,
    val attributes: List<XmlAttribute>,
    val startOffset: Int,
) {
    val children = mutableListOf<XmlNode>()
    val texts = mutableListOf<XmlText>()
    var endOffset: Int = startOffset
        internal set

    fun attribute(name: String, namespace: String? = null): XmlAttribute? =
        attributes.firstOrNull { it.name == name && it.namespace == namespace }
}
