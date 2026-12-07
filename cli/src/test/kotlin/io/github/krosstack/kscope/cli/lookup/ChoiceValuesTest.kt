package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.cli.CliEnvironment
import io.github.krosstack.kscope.cli.OutputFormat
import io.github.krosstack.kscope.cli.ResolvedOptions
import io.github.krosstack.kscope.cli.progress.ProgressMode
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.test.assertTrue

internal class ChoiceValuesTest {
    @Test
    fun `the json answer works out no value`() {
        val environment = CliEnvironment.detached()
        val options = ResolvedOptions(Path.of("."), OutputFormat.JSON, ProgressMode.NEVER, true, environment)
        val values = choiceValues(listOf("a", "b"), options) { error("A JSON answer lists no value") }
        assertTrue(values.isEmpty())
    }
}
