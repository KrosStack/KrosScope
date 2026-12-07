package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.role.Role

public object RoleWords {
    private val words = mapOf(
        Role.UI_FUNCTION to "UI function",
        Role.VIEW_MODEL to "view model",
        Role.DATABASE to "database access",
        Role.INTERFACE to "interface",
        Role.CLASS to "class",
        Role.FUNCTION to "function",
        Role.PROPERTY to "property",
        Role.TEST to "test",
        Role.GENERATED to "generated or native",
    )

    public fun of(role: Role): String = words.getValue(role)
}
