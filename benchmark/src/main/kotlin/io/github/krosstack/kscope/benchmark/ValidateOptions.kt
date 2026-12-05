package io.github.krosstack.kscope.benchmark

private const val VALIDATION_REPEATS = 3

internal class ValidateOptions(val flags: AgentFlags, val repeats: Int) {
    companion object {
        private val VALUED = setOf("--out", "--tasks", "--workspace", "--only", "--repeats", "--android-sdk")

        fun parse(args: List<String>): ValidateOptions? {
            val flags = AgentFlags.parse(args, VALUED, emptySet())
            val repeats = flags?.int("--repeats", VALIDATION_REPEATS)
            return if (flags == null || flags.value("--out") == null || repeats == null) {
                null
            } else {
                ValidateOptions(flags, repeats)
            }
        }
    }
}
