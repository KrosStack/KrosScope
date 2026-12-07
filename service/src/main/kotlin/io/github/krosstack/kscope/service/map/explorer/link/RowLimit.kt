package io.github.krosstack.kscope.service.map.explorer.link

/** Whether an answer shows its documented prefix or every retained row. */
public enum class RowLimit {
    /** The answer's bounded prefix, with any remaining count alongside it. */
    FIRST,

    /** Every row retained by the answer, still subject to its global file limit. */
    ALL,
}

internal const val FIRST_ROWS = 6

internal fun <T> List<T>.shownRows(limit: RowLimit, first: Int = FIRST_ROWS): List<T> =
    if (limit == RowLimit.FIRST && size > first + 1) take(first) else this
