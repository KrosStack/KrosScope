package io.github.krosstack.kscope.cli.text.card

/** What `analyze` prints for a name or a file: the declaration, its place, its links, its tests and its impact. */
internal data class UnitCard(
    val subject: String,
    val kind: String,
    val location: String,
    val signature: String?,
    val module: String?,
    val sourceSet: String?,
    val declares: String?,
    val dependsOn: List<UnitLink>,
    val referredBy: List<UnitLink>,
    val tests: List<String>,
    val impact: String,
    val alternatives: List<UnitAlternative>,
    val pick: String,
)
