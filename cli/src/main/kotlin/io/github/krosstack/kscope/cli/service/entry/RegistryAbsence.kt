package io.github.krosstack.kscope.cli.service.entry

internal class RegistryAbsence(private val runner: CommandRunner) {
    fun confirmed(registry: String, key: String, child: String? = null): Boolean {
        val outcome = runner.run(listOf(registry, "query", key))
        return when {
            outcome !is CommandOutcome.Finished -> false
            outcome.succeeded -> lacksEntry(outcome.output, key, child)
            outcome.exitCode == 1 && '\\' in key -> confirmed(registry, key.substringBeforeLast('\\'), key)
            else -> false
        }
    }

    private fun lacksEntry(output: String, key: String, child: String?): Boolean {
        val keys = output.lineSequence().map { it.trim() }.filter { it.startsWith(ROOT, ignoreCase = true) }.toList()
        val readable = keys.any { it.equals(expanded(key), ignoreCase = true) }
        val present = if (child == null) {
            VALUE_LINE.containsMatchIn(output)
        } else {
            keys.any { it.equals(expanded(child), ignoreCase = true) }
        }
        return readable && !present
    }

    private fun expanded(key: String): String = ROOT + key.removePrefix("HKCU")

    private companion object {
        const val ROOT = "HKEY_CURRENT_USER"
        val VALUE_LINE = Regex("(?im)^[ \\t]+${RegistryValue.NAME}[ \\t]+REG_[A-Z0-9_]+(?:[ \\t].*)?$")
    }
}
