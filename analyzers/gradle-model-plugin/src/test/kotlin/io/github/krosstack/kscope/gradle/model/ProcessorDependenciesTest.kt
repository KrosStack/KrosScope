package io.github.krosstack.kscope.gradle.model

import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessorDependenciesTest {
    private val directory: Path = Files.createTempDirectory("kscope-processor-dependencies")

    private fun project(): Project {
        val project = ProjectBuilder.builder()
            .withProjectDir(directory.resolve("lib").toFile().also { it.mkdirs() })
            .withGradleUserHomeDir(directory.resolve("home").toFile())
            .build()
        project.plugins.apply("java-library")
        return project
    }

    private fun declared(project: Project): List<Pair<Any?, Any?>> =
        (DependenciesSection.describe(project)["external"] as List<*>).map { edge ->
            (edge as Map<*, *>).let { it["configuration"] to it["coordinates"] }
        }

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `annotation processors, kapt and ksp dependencies are declared dependencies`() {
        val project = project()
        listOf("kapt", "ksp", "kspAndroid", "kaptDebug").forEach { project.configurations.create(it) }
        project.dependencies.add("annotationProcessor", "com.google.dagger:dagger-compiler:2.51")
        project.dependencies.add("testAnnotationProcessor", "org.example:test-processor:1")
        project.dependencies.add("kapt", "org.example:kapt-processor:1")
        project.dependencies.add("ksp", "androidx.room:room-compiler:2.8.5")
        project.dependencies.add("kspAndroid", "org.example:ksp-android:1")
        project.dependencies.add("kaptDebug", "org.example:kapt-debug:1")

        assertEquals(
            listOf(
                "annotationProcessor" to "com.google.dagger:dagger-compiler",
                "kapt" to "org.example:kapt-processor",
                "kaptDebug" to "org.example:kapt-debug",
                "ksp" to "androidx.room:room-compiler",
                "kspAndroid" to "org.example:ksp-android",
                "testAnnotationProcessor" to "org.example:test-processor",
            ),
            declared(project),
        )
    }
}
