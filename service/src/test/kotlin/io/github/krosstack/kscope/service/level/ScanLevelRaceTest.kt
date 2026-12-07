package io.github.krosstack.kscope.service.level

import io.github.krosstack.kscope.service.semantic.SemanticScanGuard
import io.github.krosstack.kscope.service.settings.SettingsWorkspace
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertIs

internal class ScanLevelRaceTest : LevelScanFixture() {
    @Test
    fun `trust revoked while a scan waits for the scan lock stops the scan from running the build`() {
        SettingsWorkspace().use { workspace ->
            workspace.write("kscope.toml", "level = \"exact\"\n")
            workspace.session { it.scan() }
            workspace.markIndexExact()
            trust.grant(workspace.root)
            workspace.session { scope ->
                val held = CountDownLatch(1)
                val release = CountDownLatch(1)
                val holder = thread {
                    SemanticScanGuard(scope.indexDirectory).exclusively {
                        held.countDown()
                        release.await()
                    }
                }
                held.await()
                var failure: Throwable? = null
                val scanning = thread { failure = runCatching { scope.scan() }.exceptionOrNull() }
                val limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
                while (scanning.state != Thread.State.BLOCKED && System.nanoTime() < limit) Thread.onSpinWait()
                trust.revoke(workspace.root)
                release.countDown()
                scanning.join()
                holder.join()

                assertIs<LevelRefusedException>(failure)
            }
        }
    }

    private companion object {
        const val WAIT_SECONDS = 30L
    }
}
