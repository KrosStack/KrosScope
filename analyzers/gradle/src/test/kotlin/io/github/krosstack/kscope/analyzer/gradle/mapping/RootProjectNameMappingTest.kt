package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.analyzer.gradle.BuildDocument
import io.github.krosstack.kscope.analyzer.gradle.ProjectDocument
import io.github.krosstack.kscope.analyzer.gradle.SUPPORTED_SCHEMA
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RootProjectNameMappingTest {
    private fun documentAt(path: String) = ProjectDocument(
        schema = SUPPORTED_SCHEMA,
        path = path,
        dir = "/work",
        buildDir = "/work/build",
        build = BuildDocument(name = "work", rootDir = "/work"),
    )

    @Test
    fun `the root project carries the name of the build as an attribute`() {
        assertEquals("work", ModuleAttributes.of(documentAt(":"))["gradle.rootProject.name"])
    }

    @Test
    fun `a subproject does not carry the name of the build`() {
        assertNull(ModuleAttributes.of(documentAt(":app"))["gradle.rootProject.name"])
    }
}
