package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.role.Role

internal object FlowShapes {
    private val mermaid = mapOf(
        Role.UI_FUNCTION to ("(" to ")"),
        Role.VIEW_MODEL to ("{{" to "}}"),
        Role.DATABASE to ("[(" to ")]"),
        Role.INTERFACE to ("[[" to "]]"),
        Role.CLASS to ("[" to "]"),
        Role.FUNCTION to ("([" to "])"),
        Role.PROPERTY to ("[/" to "/]"),
        Role.TEST to ("[/" to "\\]"),
        Role.GENERATED to (">" to "]"),
    )
    private val dot = mapOf(
        Role.UI_FUNCTION to "shape=tab",
        Role.VIEW_MODEL to "shape=hexagon",
        Role.DATABASE to "shape=cylinder",
        Role.INTERFACE to "shape=box, peripheries=2",
        Role.CLASS to "shape=box",
        Role.FUNCTION to "shape=box, style=rounded",
        Role.PROPERTY to "shape=parallelogram",
        Role.TEST to "shape=trapezium",
        Role.GENERATED to "shape=cds",
    )
    private val mermaidNames = mapOf(
        Role.UI_FUNCTION to "rounded box",
        Role.VIEW_MODEL to "hexagon",
        Role.DATABASE to "cylinder",
        Role.INTERFACE to "box with double sides",
        Role.CLASS to "box",
        Role.FUNCTION to "box with round ends",
        Role.PROPERTY to "slanted box",
        Role.TEST to "trapezoid",
        Role.GENERATED to "box with a point",
    )

    private val dotNames = mapOf(
        Role.UI_FUNCTION to "tabbed box",
        Role.VIEW_MODEL to "hexagon",
        Role.DATABASE to "cylinder",
        Role.INTERFACE to "box with double sides",
        Role.CLASS to "box",
        Role.FUNCTION to "rounded box",
        Role.PROPERTY to "slanted box",
        Role.TEST to "trapezoid",
        Role.GENERATED to "box with a point",
    )

    fun mermaid(role: Role, label: String): String {
        val (start, end) = mermaid.getValue(role)
        return "$start\"$label\"$end"
    }

    fun dot(role: Role): String = dot.getValue(role)

    fun dotKey(role: Role): String = "key: ${dotNames.getValue(role)} = ${RoleWords.of(role)}"

    fun key(role: Role): String = "key: ${mermaidNames.getValue(role)} = ${RoleWords.of(role)}"
}
