package io.github.krosstack.kscope.cli.lookup

import java.sql.Connection
import java.sql.Driver
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.util.Properties

internal class SymbolBatchReads private constructor(private val source: Driver) :
    Driver by source,
    AutoCloseable {
    private val batches = mutableListOf<Int>()
    val batchSizes: List<Int> get() = batches.toList()

    override fun connect(url: String?, info: Properties?): Connection? = source.connect(url, info)?.let(::record)

    override fun close() {
        DriverManager.deregisterDriver(this)
        DriverManager.registerDriver(source)
    }

    private fun record(connection: Connection): Connection = object : Connection by connection {
        override fun prepareStatement(sql: String): PreparedStatement {
            if (sql.contains(" FROM symbol WHERE id IN (")) batches += sql.count { it == '?' }
            return connection.prepareStatement(sql)
        }
    }

    companion object {
        fun record(): SymbolBatchReads {
            val source = DriverManager.getDriver("jdbc:sqlite::memory:")
            val recording = SymbolBatchReads(source)
            DriverManager.deregisterDriver(source)
            DriverManager.registerDriver(recording)
            return recording
        }
    }
}
