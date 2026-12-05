package io.github.krosstack.kscope.store

import io.github.krosstack.kscope.model.Samples
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class IndexRepositoryPathDamageProbeTest {
    @Test
    fun `an invalid stored repository directory is reported as index damage`() {
        TempDirectory().use { directory ->
            val file = directory.path.resolve("index.db")
            openedStore(file).use { it.replace(Samples.batch) }
            DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
                connection.createStatement().use { statement ->
                    assertEquals(1, statement.executeUpdate("UPDATE repository SET directory = '../outside'"))
                }
            }

            val read = IndexOutlineReader.read(file)

            assertIs<IndexState.Damaged>(assertIs<IndexRead.Unusable>(read).state)
        }
    }
}
