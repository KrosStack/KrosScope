package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class CrossModuleRetentionTest : LinkerTestBase() {
    private val manifest = "app/src/debug/AndroidManifest.xml"

    @Test
    fun `a missing dimension strategy can select a flavor despite an exact variant name`() {
        val base = DependencyVariants.model(flavors = listOf("free"), dependencyFlavors = listOf("free", "paid"))
        val lib = DroidModel.moduleId(":lib")
        val template = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "main") }
        val paid = template.copy(
            id = DroidModel.sourceSetId(":lib", "paid"),
            name = "paid",
            roots = template.roots.map {
                it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/paid/")))
            },
            variants = base.variants.filter { it.module == lib && "paid" in it.flavors }.map { it.id },
        )
        val model = base.copy(
            sourceSets = base.sourceSets + paid,
            modules = base.modules.map {
                when (it.id) {
                    lib -> it.copy(attributes = it.attributes + ("android.flavorDimensions" to "backend"))

                    DroidModel.moduleId(":app") ->
                        it.copy(attributes = it.attributes + ("android.flavorDimensions" to "tier"))

                    else -> it
                }
            },
        )
        val answer = ClassAnswers(tree(model), listOf(declared("p.Service", ":lib", "paid")))
            .of("p.Service", inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@paid:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `dependency flavor names without dimensions do not prove a mismatch`() {
        val base = DependencyVariants.model(flavors = listOf("free"), dependencyFlavors = listOf("free", "paid"))
        val template = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "debug") }
        val paid = template.copy(
            id = DroidModel.sourceSetId(":lib", "paidDebug"),
            name = "paidDebug",
            roots = template.roots.map {
                it.copy(directory = RepoPath(it.directory.value.replace("/debug/", "/paidDebug/")))
            },
            variants = base.variants.filter { it.module == template.module && it.name == "paidDebug" }.map { it.id },
        )
        val tree = tree(base.copy(sourceSets = base.sourceSets + paid))
        val answer = ClassAnswers(tree, listOf(declared("p.Service", ":lib", "paidDebug")))
            .of("p.Service", inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@paidDebug:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `dependency flavor precedence keeps the result on main`() {
        val base = combinedFlavorModel()
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "main") }
        val flavors = listOf("alpha", "zeta").map { name ->
            main.copy(
                id = DroidModel.sourceSetId(":lib", name),
                name = name,
                roots = main.roots.map {
                    it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/$name/")))
                },
            )
        }
        val layout = "app/src/debug/res/layout/dependency.xml"
        val tree = SampleTree(
            "droid",
            model = base.copy(sourceSets = base.sourceSets + flavors),
            overrides = mapOf(
                layout to "<View value=\"@string/title\"/>",
                "lib/src/alpha/res/values/strings.xml" to "<resources><string name=\"title\">a</string></resources>",
                "lib/src/zeta/res/values/strings.xml" to "<resources><string name=\"title\">z</string></resources>",
            ),
        )
        val answer = link(tree).answer("string/title", layout)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@alpha:android/res/string/title.", answer.target())
    }

    private fun combinedFlavorModel(): BuildModel {
        val base = DependencyVariants.model(dependencyFlavors = listOf("alpha"))
        val variants = base.variants.filter { it.module == DroidModel.moduleId(":lib") }.associate {
            val name = it.name.replace("alpha", "alphaZeta")
            it.id to it.copy(
                id = VariantId("${it.module.value}#variant/$name"),
                name = name,
                flavors = listOf("alpha", "zeta"),
            )
        }
        return base.copy(
            variants = base.variants.map { variants[it.id] ?: it },
            sourceSets = base.sourceSets.map { sourceSet ->
                sourceSet.copy(variants = sourceSet.variants.map { variants[it]?.id ?: it })
            },
        )
    }

    private fun tree(model: BuildModel): SampleTree = SampleTree(
        "droid",
        model = model,
        overrides = mapOf(
            manifest to "<manifest><application><service android:name=\"p.Service\" " +
                "xmlns:android=\"http://schemas.android.com/apk/res/android\"/></application></manifest>",
        ),
    )
}
