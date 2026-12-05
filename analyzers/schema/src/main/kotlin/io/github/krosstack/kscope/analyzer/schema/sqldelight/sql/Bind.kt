package io.github.krosstack.kscope.analyzer.schema.sqldelight.sql

/**
 * A bind argument of a statement, `?`, `?1` or `:name`. A name used twice is one argument; each `?` is its own.
 * [name] is set for `:name` and null for the positional forms.
 */
internal class Bind(val key: String, val name: String?, val offset: Int, val context: BindContext?)
