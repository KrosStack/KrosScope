package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

internal object ReferenceResolutionCases {
    private const val HELPER = "fun setup(project: Project) { project.plugins.apply(\"java\") }"

    val all: List<ReferenceResolutionCase> = listOf(
        ReferenceResolutionCase("same file public", sources(topLevel = HELPER)),
        ReferenceResolutionCase("same file private", sources(topLevel = "private $HELPER")),
        ReferenceResolutionCase("other file public", sources(helper = "package acme\n$HELPER")),
        ReferenceResolutionCase(
            "other package without import",
            sources(helper = "package conventions\n$HELPER"),
        ),
        ReferenceResolutionCase(
            "other file private",
            sources(imports = "import library.setup", helper = "package acme\nprivate $HELPER"),
            inlined = false,
        ),
        ReferenceResolutionCase(
            "private namesake in another file",
            sources(topLevel = HELPER, helper = "package acme\nprivate $HELPER"),
        ),
        ReferenceResolutionCase("own member", sources(member = HELPER)),
        ReferenceResolutionCase("own private member", sources(member = "private $HELPER")),
        ReferenceResolutionCase("own companion", sources(member = "companion object { $HELPER }")),
        ReferenceResolutionCase(
            "private member of companion",
            sources(member = "companion object { private $HELPER }"),
        ),
        ReferenceResolutionCase(
            "imported object",
            sources(imports = "import acme.Helpers.setup", helper = "package acme\nobject Helpers { $HELPER }"),
        ),
        ReferenceResolutionCase(
            "explicitly imported object configure helper",
            sources(
                imports = "import conventions.Helpers.configure",
                helper = "package conventions\nobject Helpers { ${HELPER.replace("setup", "configure")} }",
                call = "configure(target)",
            ),
            callName = "configure",
        ),
        ReferenceResolutionCase(
            "private member of unrelated class",
            sources(helper = "package acme\nclass Helpers { private $HELPER }"),
            inlined = false,
        ),
        ReferenceResolutionCase(
            "private object member",
            sources(
                imports = "import acme.Helpers.setup",
                helper = "package acme\nobject Helpers { private $HELPER }",
            ),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "imported companion",
            sources(
                imports = "import acme.Helpers.Companion.setup",
                helper = "package acme\nclass Helpers { companion object { $HELPER } }",
            ),
        ),
        ReferenceResolutionCase(
            "private member of unrelated companion",
            sources(
                imports = "import acme.Helpers.Companion.setup",
                helper = "package acme\nclass Helpers { companion object { private $HELPER } }",
            ),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "two top level helpers",
            sources(topLevel = HELPER, helper = "package conventions\n$HELPER"),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "member and top level helpers",
            sources(topLevel = HELPER, member = HELPER),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "helper taking a lambda",
            sources(
                topLevel = "fun setup(project: Project, action: () -> Unit) { action() }",
                call = "setup(target) {}",
            ),
            inlined = false,
            notInlined = listOf("setup"),
            hasLambda = true,
        ),
        ReferenceResolutionCase(
            "explicit top level import",
            sources(imports = "import conventions.setup", helper = "package conventions\n$HELPER"),
        ),
        ReferenceResolutionCase(
            "star top level import",
            sources(imports = "import conventions.*", helper = "package conventions\n$HELPER"),
        ),
        ReferenceResolutionCase(
            "explicit and star imports of one helper",
            sources(
                imports = "import conventions.setup\nimport conventions.*",
                helper = "package conventions\n$HELPER",
            ),
        ),
        ReferenceResolutionCase(
            "redundant same package explicit import",
            sources(imports = "import acme.setup", helper = "package acme\n$HELPER"),
        ),
        ReferenceResolutionCase(
            "unread named import",
            sources(topLevel = HELPER, imports = "import external.setup"),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "unread star import",
            sources(topLevel = HELPER, imports = "import external.*"),
        ),
        ReferenceResolutionCase(
            "member with wrong arity",
            sources(topLevel = HELPER, member = "fun setup() {}"),
        ),
        ReferenceResolutionCase(
            "alias names the imported helper",
            sources(
                imports = "import conventions.configure as setup",
                helper = "package conventions\nfun configure(project: Project) { project.plugins.apply(\"java\") }",
            ),
        ),
        ReferenceResolutionCase("missing helper", sources(), inlined = false),
        ReferenceResolutionCase(
            "unread superclass without a declared helper namesake",
            mapOf(
                "ConventionPlugin.kt" to """
                    package acme
                    $HELPER
                    class ConventionPlugin : external.Base(), Plugin<Project> {
                        override fun apply(target: Project) { setup(target) }
                    }
                """.trimIndent(),
            ),
            inlined = true,
            notInlined = emptyList(),
        ),
    )

    private fun sources(
        topLevel: String = "",
        member: String = "",
        imports: String = "",
        helper: String = "",
        call: String = "setup(target)",
    ): Map<String, String> = mapOf(
        "Helpers.kt" to helper,
        "ConventionPlugin.kt" to """
            package acme
            $imports
            $topLevel
            class ConventionPlugin : Plugin<Project> {
                $member
                override fun apply(target: Project) { $call }
            }
        """.trimIndent(),
    )
}
