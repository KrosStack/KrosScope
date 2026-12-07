package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.VariantId
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FlavorPrecedenceProbeTest : LinkerTestBase() {
    private val layout = "app/src/zetaAlphaDebug/res/layout/screen.xml"

    @Test
    fun `the first flavor dimension wins over the alphabetically first flavor`() {
        val answer = link(tree(listOf("zeta", "alpha"))).answer("string/title", layout)
        assertEquals(":app@zeta:android/res/string/title.", answer.target())
    }

    @Test
    fun `the combined flavors win over an individual flavor`() {
        val answer = link(tree(listOf("zeta", "alpha", "zetaAlpha"))).answer("string/title", layout)
        assertEquals(":app@zetaAlpha:android/res/string/title.", answer.target())
    }

    private fun tree(definitions: List<String>): SampleTree {
        val base = DroidModel.standard()
        val variant = base.variants.first().copy(
            id = VariantId("repo//:app#variant/zetaAlphaDebug"),
            name = "zetaAlphaDebug",
            flavors = listOf("zeta", "alpha"),
        )
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "main") }
        val sourceSets = (definitions + variant.name).map { name ->
            main.copy(
                id = DroidModel.sourceSetId(":app", name),
                name = name,
                roots = main.roots.map {
                    it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/$name/")))
                },
                variants = listOf(variant.id),
            )
        }
        val values = definitions.associate { name ->
            "app/src/$name/res/values/strings.xml" to "<resources><string name=\"title\">$name</string></resources>"
        }
        return SampleTree(
            "droid",
            model = base.copy(variants = listOf(variant), sourceSets = base.sourceSets + sourceSets),
            overrides = values + (layout to "<View value=\"@string/title\"/>"),
        )
    }
}
