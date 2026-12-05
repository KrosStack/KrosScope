package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch
import kotlinx.serialization.Serializable

/** A selectable container or file with the label and icon used in a picture row. */
@Serializable
public data class InsideNode(
    public val node: String,
    public val kind: String,
    public val label: String,
    public val icon: String,
)

internal fun ExplorerBranch.insideLabel(moduleName: String = label): String = when (kind) {
    "directory" -> label.trimEnd('/').substringAfterLast('/')
    "module" -> moduleName.takeUnless { it == ":" } ?: label
    else -> label
}

internal fun ExplorerBranch.insideNode(): InsideNode = InsideNode(id, kind, insideLabel(), icon = kind)
