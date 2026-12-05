package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.analyzer.gradle.AndroidDocument
import io.github.krosstack.kscope.analyzer.gradle.AndroidSourceSetDocument
import io.github.krosstack.kscope.analyzer.gradle.BuildDocument
import io.github.krosstack.kscope.analyzer.gradle.JavaSourceSetDocument
import io.github.krosstack.kscope.analyzer.gradle.KotlinDocument
import io.github.krosstack.kscope.analyzer.gradle.KotlinSourceSetDocument
import io.github.krosstack.kscope.analyzer.gradle.ProjectDocument
import io.github.krosstack.kscope.analyzer.gradle.workspace.WorkspacePaths
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SourceRootKind
import io.github.krosstack.kscope.spi.SourceRootConfiguration
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClearedSourceKindsTest {
    private val root: Path = Files.createTempDirectory("kscope-cleared-kinds")

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    private fun base(): ProjectDocument {
        Files.createDirectories(root.resolve("src/main"))
        val directory = root.toString().replace('\\', '/')
        return ProjectDocument(
            schema = 1,
            path = ":",
            dir = directory,
            buildDir = "$directory/build",
            build = BuildDocument("test", directory),
            plugins = listOf("java"),
        )
    }

    private fun configured(document: ProjectDocument): List<String> {
        val model = BuildModelMapper(RepositoryId("test"), WorkspacePaths(root)).map(listOf(document)).model
        return SourceRootConfiguration.configuredKinds(model.modules.single(), "main").map(SourceRootKind::value)
    }

    @Test
    fun `an empty Android directory list cannot establish explicit configuration`() {
        val document = base().copy(
            android = AndroidDocument(
                "dsl",
                sourceSets = listOf(AndroidSourceSetDocument("main", mapOf("aidl" to emptyList()))),
            ),
        )
        assertEquals(emptyList(), configured(document))
    }

    @Test
    fun `empty Kotlin and Java lists cannot distinguish clearing from absent conventions`() {
        val document = base().copy(
            kotlin = KotlinDocument(sourceSets = listOf(KotlinSourceSetDocument("main", kotlinDirs = emptyList()))),
            java = listOf(JavaSourceSetDocument("main", resourceDirs = emptyList())),
        )
        assertEquals(emptyList(), configured(document))
    }

    @Test
    fun `missing directory fields do not claim a kind was configured`() {
        val document = base().copy(java = listOf(JavaSourceSetDocument("main")))
        val java = document.java.orEmpty().single()
        assertNull(java.javaDirs)
        assertNull(java.resourceDirs)
        assertNull(KotlinSourceSetDocument("main").kotlinDirs)
        assertNull(KotlinSourceSetDocument("main").resourceDirs)
        assertEquals(emptyList(), configured(document))
    }

    @Test
    fun `conventional directory values do not claim explicit configuration`() {
        val document = base()
        val conventional = "${document.dir}/src/main"
        assertEquals(
            emptyList(),
            configured(
                document.copy(
                    kotlin = KotlinDocument(
                        sourceSets = listOf(KotlinSourceSetDocument("main", listOf("$conventional/kotlin"))),
                    ),
                    java = listOf(JavaSourceSetDocument("main", listOf("$conventional/java"))),
                    android = AndroidDocument(
                        "dsl",
                        sourceSets = listOf(
                            AndroidSourceSetDocument("main", mapOf("aidl" to listOf("$conventional/aidl"))),
                        ),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `unconfigured sample modules have no source kind attributes`() {
        val sample = SampleModel.load("kmp-android-library.json")
        assertTrue(
            sample.model.modules.all { module ->
                module.attributes.keys.none { it.startsWith("kscope.source-kinds.") }
            },
        )
    }
}
