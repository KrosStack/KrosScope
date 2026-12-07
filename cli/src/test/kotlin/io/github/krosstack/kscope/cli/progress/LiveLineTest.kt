package io.github.krosstack.kscope.cli.progress

import kotlin.test.Test
import kotlin.test.assertTrue

class LiveLineTest {
    private val screen = StringBuilder()

    @Test
    fun `a terminal narrower than the ellipsis still shows a status line`() {
        val live = LiveLine(ProgressScreen(3, true) { screen.append(it) })

        live.show("a status message that does not fit")

        assertTrue(screen.isNotEmpty())
    }
}
