package io.github.krosstack.kscope.store

import io.github.krosstack.kscope.model.Samples
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertIs

class IndexOutlineReaderDamageTest {
    @Test
    fun `a stored unit kind that no kind names is a damaged index`() {
        TempDirectory().use { directory ->
            val file = directory.path.resolve("index.db")
            openedStore(file).use { it.replace(Samples.batch) }
            DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
                connection.createStatement().use { it.executeUpdate("UPDATE owner_unit SET kind = 'artifacs'") }
            }

            val read = IndexOutlineReader.read(file)

            assertIs<IndexState.Damaged>(assertIs<IndexRead.Unusable>(read).state)
        }
    }
}
