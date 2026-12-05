package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/** A character of SQL code, outside comments, string literals and quoted identifiers, with its offset in the text. */
internal data class CodeCharacter(val offset: Int, val value: Char)
