package io.github.krosstack.kscope.analyzer.gradle.statics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComputedValuesStaticTest {
    @Test
    fun `Kotlin parser evidence leaves computed SDK directory and resource overrides unresolved`() {
        StaticWorkspace("computed-values").use { tree ->
            val result = tree.provided()
            val module = result.module(":lib")
            val settings = setOf(
                "android.compileSdk",
                "compose.resources.packageOfResClass",
                "compose.resources.publicResClass",
            )

            assertEquals(settings, module.unresolvedSettings.keys)
            assertTrue(settings.none { it in module.attributes })
            assertTrue(
                result.edgesOf(":lib").all { it.resolution is io.github.krosstack.kscope.model.Resolution.Unresolved },
            )
            assertEquals(1, result.problems("gradle.static.dependency-not-analysed").size)
            assertEquals(3, result.problems("gradle.static.value-not-analysed").size)
        }
    }

    @Test
    fun `a computed catalog sdk has no exact value and names compileSdk once`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'")
            tree.write("gradle/libs.versions.toml", "[versions]\nsdk = \"35\"\n")
            tree.write(
                "lib/build.gradle",
                """
                plugins { id 'com.android.library' }
                android { compileSdk = libs.versions.sdk.get().toInteger() + 1 }
                """.trimIndent(),
            )
            val result = tree.provided()

            assertNull(result.module(":lib").attributes["android.compileSdk"])
            assertTrue("android.compileSdk" in result.module(":lib").unresolvedSettings)
            assertTrue(result.problems("gradle.static.value-not-analysed").single().message.contains("compileSdk"))
        }
    }

    @Test
    fun `a computed file tree directory does not depend on the literal prefix`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'")
            tree.write(
                "lib/build.gradle",
                """
                plugins { id 'java-library' }
                dependencies { implementation fileTree(dir: 'libs/' + flavor, include: ['*.jar']) }
                """.trimIndent(),
            )
            val result = tree.provided()

            assertTrue(
                result.edgesOf(":lib").none { it.resolution is io.github.krosstack.kscope.model.Resolution.Resolved },
            )
            assertTrue(result.problems("gradle.static.dependency-not-analysed").single().message.contains("fileTree"))
        }
    }

    @Test
    fun `computed resource overrides remove earlier values and diagnose each setting`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "rootProject.name = 'cmp'; include ':lib'")
            tree.write(
                "lib/build.gradle",
                """
                plugins { id 'org.jetbrains.compose' }
                compose.resources { packageOfResClass = 'old.resources'; publicResClass = true }
                compose.resources { packageOfResClass = resourcePackage(); publicResClass = publicResources() }
                """.trimIndent(),
            )
            val result = tree.provided()
            val attributes = result.module(":lib").attributes

            assertNull(attributes["compose.resources.packageOfResClass"])
            assertNull(attributes["compose.resources.publicResClass"])
            assertEquals(
                setOf("compose.resources.packageOfResClass", "compose.resources.publicResClass"),
                result.module(":lib").unresolvedSettings.keys,
            )
            val problems = result.problems("gradle.static.value-not-analysed")
            assertEquals(1, problems.count { "packageOfResClass" in it.message })
            assertEquals(1, problems.count { "publicResClass" in it.message })
        }
    }

    @Test
    fun `a later literal recovers resource settings after a computed override`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'")
            tree.write(
                "lib/build.gradle",
                """
                plugins { id 'org.jetbrains.compose' }
                compose.resources { packageOfResClass = resourcePackage(); publicResClass = publicResources() }
                compose.resources { packageOfResClass = 'new.resources'; publicResClass = false }
                """.trimIndent(),
            )
            val result = tree.provided()

            assertEquals("new.resources", result.module(":lib").attributes["compose.resources.packageOfResClass"])
            assertNull(result.module(":lib").attributes["compose.resources.publicResClass"])
            assertEquals(emptyMap(), result.module(":lib").unresolvedSettings)
            assertEquals(emptyList(), result.problems("gradle.static.value-not-analysed"))
        }
    }

    @Test
    fun `a computed setter after an assignment is unresolved in the same block`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'")
            tree.write(
                "lib/build.gradle",
                """
                plugins { id 'org.jetbrains.compose' }
                compose.resources {
                    packageOfResClass = 'old.resources'
                    packageOfResClass.set(resourcePackage())
                    publicResClass = true
                    publicResClass.set(publicResources())
                }
                """.trimIndent(),
            )
            val result = tree.provided()

            assertNull(result.module(":lib").attributes["compose.resources.packageOfResClass"])
            assertNull(result.module(":lib").attributes["compose.resources.publicResClass"])
            assertEquals(2, result.problems("gradle.static.value-not-analysed").size)
        }
    }

    @Test
    fun `a compound package override is unknown and retains no earlier literal`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'")
            tree.write(
                "lib/build.gradle",
                "\n" +
                    "plugins { id 'org.jetbrains.compose' }\n" +
                    "compose.resources { packageOfResClass = 'old.resources'; packageOfResClass += '.extra' }\n",
            )
            val result = tree.provided()

            assertNull(result.module(":lib").attributes["compose.resources.packageOfResClass"])
            assertTrue("compose.resources.packageOfResClass" in result.module(":lib").unresolvedSettings)
            assertEquals(1, result.problems("gradle.static.value-not-analysed").size)
        }
    }
}
