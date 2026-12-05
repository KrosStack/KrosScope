package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.model.RelationKind

public object LinkWords {
    private val words = mapOf(
        "calls" to ("calls" to "is called by"),
        "references:read" to ("reads" to "is read by"),
        "references:write" to ("writes" to "is written by"),
        "references:callable-reference" to ("passes on as a callback" to "is passed on as a callback by"),
        "references" to ("refers to" to "is referred to by"),
        "type-uses" to ("uses as a type" to "is used as a type by"),
        "extends" to ("extends" to "is extended by"),
        "implements" to ("implements" to "is implemented by"),
        "overrides" to ("overrides" to "is overridden by"),
        "tests" to ("tests" to "is tested by"),
        "generates" to ("generates" to "is generated from"),
        "binds" to ("binds to" to "is bound from"),
        "binds:query-table" to ("queries" to "is queried by"),
        "binds:implementer" to ("is implemented by" to "implements"),
        "binds:override" to ("is implemented by" to "implements"),
        "binds:parcelable-class" to ("is implemented by" to "implements"),
        "binds:native-library" to ("loads native code from" to "provides native code loaded by"),
        "binds:openapi-route" to ("is served by" to "serves"),
        "depends-on" to ("declares a dependency on" to "is a declared dependency of"),
        "depends-on:maven-coordinates" to ("depends on, by Maven coordinates" to "is a Maven dependency of"),
        "depends-on:jvm-library" to ("depends on, through a JAR file" to "is the JAR dependency of"),
        "depends-on:generator-input" to ("generates code from" to "is used to generate code in"),
        "depends-on:web-bundle" to ("bundles the web build of" to "is bundled by"),
        "co-changes-with" to ("often changes together with" to "often changes together with"),
        "imports" to ("imports" to "is imported by"),
        "actualizes" to ("is the actual of" to "is the expected of"),
    )

    public fun outgoing(kind: String, subKind: String? = null): String = pair(kind, subKind)?.first ?: kind

    public fun incoming(kind: String, subKind: String? = null): String = pair(kind, subKind)?.second ?: kind

    public fun outgoing(kind: RelationKind, subKind: String? = null): String = outgoing(wireName(kind), subKind)

    public fun incoming(kind: RelationKind, subKind: String? = null): String = incoming(wireName(kind), subKind)

    private fun pair(kind: String, subKind: String?): Pair<String, String>? = words["$kind:$subKind"] ?: words[kind]

    private fun wireName(kind: RelationKind): String = kind.name.lowercase().replace('_', '-')
}
