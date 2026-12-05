package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.analyzer.gradle.ModelDocuments
import io.github.krosstack.kscope.analyzer.gradle.workspace.WorkspacePaths
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.Resolution
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessorDependencyMappingTest {
    @Test
    fun `processor project dependencies carry their role on the edge`() {
        val workspace = Path.of("workspace").toAbsolutePath().normalize()
        val root = workspace.toString().replace('\\', '/')
        val configurations = listOf(
            "kapt",
            "kaptDebug",
            "ksp",
            "kspCommonMainMetadata",
            "annotationProcessor",
            "debugAnnotationProcessor",
            "implementation",
        )
        val dependencies = configurations.joinToString(",") {
            """{"configuration":"$it","path":":processor"}"""
        }
        val documents = ModelDocuments.parse(
            """[{"schema":1,"path":":app","dir":"$root/app","buildDir":"$root/app/build",
                "build":{"name":"sample","rootDir":"$root"},"plugins":["java-library"],
                "dependencies":{"projects":[$dependencies]}},
                {"schema":1,"path":":processor","dir":"$root/processor","buildDir":"$root/processor/build",
                "build":{"name":"sample","rootDir":"$root"},"plugins":["java-library"]}]""",
        )
        val model = BuildModelMapper(RepositoryId("sample"), WorkspacePaths(workspace)).map(documents).model
        val edges = model.dependencies

        assertEquals(7, edges.size)
        assertEquals(
            configurations.associateWith { if (it == "implementation") null else "processor" },
            edges.associate { it.attributes.getValue("configuration") to it.attributes["gradle.dependency.role"] },
        )
        assertEquals(
            List(7) { "sample//:processor" },
            edges.map { ((it.resolution as Resolution.Resolved).target as NodeRef.OfModule).id.value },
        )
    }
}
