package io.github.krosstack.kscope.service.level

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.TemporaryTree
import io.github.krosstack.kscope.service.settings.SettingsWorkspace
import io.github.krosstack.kscope.service.trust.TrustStore
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.AfterTest
import kotlin.test.assertEquals

internal open class LevelScanFixture {
    protected val home: Path = Files.createTempDirectory("kscope-level-home")
    protected val trust = TrustStore(home.resolve(TrustStore.FILE_NAME))

    @AfterTest
    fun cleanUp() {
        TemporaryTree.delete(home)
    }

    protected fun <T> SettingsWorkspace.session(options: OpenOptions = options(), block: (KrosScope) -> T): T =
        KrosScope.open(root, options, { null }, trust).use(block)

    protected fun SettingsWorkspace.markIndexExact() {
        DriverManager.getConnection("jdbc:sqlite:$indexFile").use { connection ->
            connection.createStatement().use {
                assertEquals(
                    1,
                    it.executeUpdate(
                        "UPDATE producer SET name = 'kscope.build.gradle.tooling' " +
                            "WHERE name = 'kscope.build.gradle.static'",
                    ),
                )
            }
        }
    }
}
