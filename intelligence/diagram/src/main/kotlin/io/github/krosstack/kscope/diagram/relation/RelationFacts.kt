package io.github.krosstack.kscope.diagram.relation

public data class RelationFacts(
    public val uses: Int,
    public val bindings: Int,
    public val isDeclared: Boolean,
    public val isOnlyFromTests: Boolean,
    public val other: Int,
) {
    public fun short(context: RelationContext): RelationShort = RelationShort(
        counts = buildList {
            if (uses > 0) add(relationCount(uses, "use"))
            if (bindings > 0) add(relationCount(bindings, "binding"))
        },
        tags = tags(context),
    )

    private fun tags(context: RelationContext): List<RelationTag> = buildList {
        if (isUndeclared(context)) {
            add(RelationTag("undeclared", "The code uses it, and no build file declares the dependency."))
        }
        if (isOnlyFromTests) add(RelationTag("tests", "Only tests need it."))
    }

    private fun isUndeclared(context: RelationContext): Boolean = context.canBeDeclared && !isDeclared && uses > 0
}

public fun relationOf(links: Iterable<SummedLink>): RelationFacts {
    val tally = RelationTally()
    links.forEach(tally::include)
    return tally.facts()
}

public fun relationCount(count: Int, unit: String): String {
    val grouped = count.toString().reversed().chunked(GROUP_DIGITS).joinToString(",").reversed()
    return "$grouped $unit${if (count == 1) "" else "s"}"
}

private const val GROUP_DIGITS = 3
