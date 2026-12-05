package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.types

import io.github.krosstack.kscope.analyzer.schema.sqldelight.sql.ColumnType

private val sqlTypes: Map<String, String> = buildMap {
    listOf("INTEGER", "BIGINT", "INT8", "UNSIGNED BIG INT").forEach { put(it, "Long") }
    listOf("INT", "MEDIUMINT").forEach { put(it, "Int") }
    listOf("SMALLINT", "INT2").forEach { put(it, "Short") }
    put("TINYINT", "Byte")
    put("BOOLEAN", "Boolean")
    listOf("TEXT", "VARCHAR", "CHAR", "CHARACTER", "NCHAR", "NVARCHAR", "CLOB").forEach { put(it, "String") }
    listOf("REAL", "DOUBLE", "FLOAT").forEach { put(it, "Double") }
    put("BLOB", "ByteArray")
}

/** The Kotlin types that SQLDelight gives the SQL types of its SQLite dialect. */
internal object SqlTypes {
    fun kotlinTypeOf(sqlType: String, isNullable: Boolean): ColumnType {
        val known = sqlTypes[sqlType.uppercase()]
        return ColumnType(known ?: "Any", isNullable, isGuess = known == null)
    }
}
