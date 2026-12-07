package io.github.krosstack.kscope.analyzer.gradle.statics.plugin

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import kotlin.test.Test
import kotlin.test.assertEquals

class UnrepresentedStatementStaticTest {
    @Test
    fun `an unrepresented Groovy statement in a plugins block is not a plugin`() {
        StaticWorkspace("android-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                "plugins { id 'com.android.application'; assert true; id 'org.jetbrains.kotlin.android' }",
            )

            assertEquals(
                listOf("com.android.application", "org.jetbrains.kotlin.android"),
                tree.provided().module(":app").plugins,
            )
        }
    }

    @Test
    fun `an unrepresented Groovy statement beside legacy plugin applications is not a plugin`() {
        StaticWorkspace("android-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                """
                apply plugin: 'com.android.application'
                assert true
                apply plugin: 'org.jetbrains.kotlin.android'
                """.trimIndent(),
            )

            assertEquals(
                listOf("com.android.application", "org.jetbrains.kotlin.android"),
                tree.provided().module(":app").plugins,
            )
        }
    }
}
