package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.flow.role.Role

internal class ExplorerKeyBuilder {
    fun build(): ExplorerKey = ExplorerKey(
        Role.entries.map(::describe),
        PictureKeyBuilder().build(),
    )
}

internal fun describe(role: Role): ExplorerRole = when (role) {
    Role.UI_FUNCTION -> ExplorerRole(role, "UI function", "has the annotation @Composable")

    Role.VIEW_MODEL -> ExplorerRole(role, "View model", "has the annotation @HiltViewModel")

    Role.DATABASE -> ExplorerRole(role, "Database access", "a Room @Dao, @Entity or @Database, or a table of a schema")

    Role.INTERFACE -> ExplorerRole(role, "Interface", "declared as an interface")

    Role.CLASS -> ExplorerRole(role, "Class", "declared as a class or object")

    Role.FUNCTION -> ExplorerRole(role, "Function", "declared as a function")

    Role.PROPERTY -> ExplorerRole(role, "Property", "declared as a property")

    Role.TEST -> ExplorerRole(role, "Test", "has a test annotation or is in a test class")

    Role.GENERATED -> ExplorerRole(
        role,
        "Generated or native",
        "generated code, a native function, a route, or an item of a spec or a build file",
    )
}
