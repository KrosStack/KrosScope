package io.github.krosstack.kscope.analyzer.history

/** One commit: the author, by e-mail, the [files] it touched that interest us, and how many files it touched in all. */
internal class GitCommit(val author: String, val files: List<String>, val size: Int = files.size) {
    /** The commit as seen from the directory [prefix] of the work tree, which ends with `/` or is empty. */
    fun within(prefix: String): GitCommit =
        GitCommit(author, files.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }, size)
}

/** The commits of `git log` in the format [argumentsFor] asks for, newest first. */
internal object CommitLog {
    const val MAX_COMMITS = 2_000

    fun argumentsFor(revision: String): List<String> = listOf(
        "log",
        "--no-merges",
        "-n",
        MAX_COMMITS.toString(),
        "--no-renames",
        "--name-only",
        "-z",
        "--encoding=UTF-8",
        "--format=%x00%x1e%H%x1f%ae",
        revision,
        "--",
    )

    private const val FIELD_SEPARATOR = '\u001F'
    private const val NAME_SEPARATOR = '\u0000'

    fun parse(output: String): List<GitCommit> = output.removePrefix(NAME_SEPARATOR.toString())
        .split("$NAME_SEPARATOR$NAME_SEPARATOR").filter { it.isNotEmpty() }.map(::commitOf)

    private fun commitOf(record: String): GitCommit {
        val header = record.substringBefore(NAME_SEPARATOR)
        val names = record.substringAfter(NAME_SEPARATOR, "").removePrefix("\n")
        val author = header.substringAfter(FIELD_SEPARATOR)
        return GitCommit(author, names.split(NAME_SEPARATOR).filter { it.isNotEmpty() }.distinct())
    }
}
