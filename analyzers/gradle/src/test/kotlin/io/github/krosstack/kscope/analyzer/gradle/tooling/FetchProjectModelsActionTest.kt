package io.github.krosstack.kscope.analyzer.gradle.tooling

import kotlin.test.Test
import kotlin.test.assertEquals

class FetchProjectModelsActionTest {
    private fun fetched(root: FakeBuild): String = FetchProjectModelsAction().execute(FakeBuilds(root).controller)

    @Test
    fun `a buildSrc build that only the editable builds list is fetched with the root build`() {
        val root = FakeBuild("root")
        root.editable += FakeBuild("buildSrc")

        assertEquals("[\"root\",\"buildSrc\"]", fetched(root))
    }

    @Test
    fun `builds that include each other are fetched once each`() {
        val root = FakeBuild("root")
        val other = FakeBuild("other")
        root.included += other
        other.included += root

        assertEquals("[\"root\",\"other\"]", fetched(root))
    }

    @Test
    fun `a build included by two builds is fetched once`() {
        val root = FakeBuild("root")
        val left = FakeBuild("left")
        val right = FakeBuild("right")
        val shared = FakeBuild("shared")
        root.included += listOf(left, right)
        left.included += shared
        right.included += shared

        assertEquals("[\"root\",\"left\",\"shared\",\"right\"]", fetched(root))
    }
}
