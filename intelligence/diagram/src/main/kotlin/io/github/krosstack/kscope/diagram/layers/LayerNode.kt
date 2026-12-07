package io.github.krosstack.kscope.diagram.layers

/** A box identified by [key]; [name] orders boxes for people before ties are broken by key. */
public data class LayerNode(
    /** Identity shared with edge endpoints; duplicate keys are rejected even when names differ. */
    public val key: String,
    /** Human ordering label, compared lexicographically before the key. */
    public val name: String,
)
