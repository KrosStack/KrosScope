package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlParsing
import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.SqlText

private val sqliteIsNot = Regex("""\bIS\s+NOT\b(?!\s+DISTINCT\b)""", RegexOption.IGNORE_CASE)
private val sqliteIs = Regex("""\bIS\b(?!\s+(?:NOT|DISTINCT)\b)""", RegexOption.IGNORE_CASE)
private val sqliteNotNull = Regex("""\bNOT\s*NULL\b""", RegexOption.IGNORE_CASE)

internal object RoomQueryTables {
    fun namesIn(sql: String): Set<String> {
        val tableQuery = SqlText.mapCode(SqlText.withoutComments(sql)) { code ->
            code.replace("==", "=").replace(sqliteIsNot, "<>").replace(sqliteIs, "=")
                .replace(sqliteNotNull, "<> NULL")
        }
        val parsed = SqlParsing.parse(tableQuery)
        return (parsed?.reads.orEmpty() + parsed?.writes.orEmpty()).map { it.lowercase() }.toSet()
    }
}
