package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SameModuleFlavorTest : LinkerTestBase() {
    private val manifest = "app/src/free/AndroidManifest.xml"
    private val layout = "app/src/free/res/layout/screen.xml"

    @Test
    fun `disjoint flavor memberships exclude same module classes without recorded dimensions`() {
        val answer = ClassAnswers(tree(), listOf(declared("p.Service", ":app", "paid")))
            .of("p.Service", inFile = manifest)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `disjoint flavor memberships exclude same module resources without recorded dimensions`() {
        val answer = link(tree()).answer("string/paid_title", layout)
        assertEquals(
            Resolution.Unresolved("string/paid_title", ReasonCode("android.resource.not-found")),
            answer.resolution,
        )
    }

    @Test
    fun `disjoint flavor memberships exclude consumer scoped edges without recorded dimensions`() {
        val base = model()
        val scoped = base.copy(
            dependencies = listOf(
                DependencyVariants.dependency(":app", ":lib", DroidModel.sourceSetId(":app", "paid")),
            ),
        )
        val answer = ClassAnswers(tree(scoped), listOf(declared("p.Service", ":lib", "main")))
            .of("p.Service", inFile = manifest)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `disjoint memberships exclude same module classes without variant records`() {
        val model = model().copy(variants = emptyList())
        val answer = ClassAnswers(tree(model), listOf(declared("p.Service", ":app", "paid")))
            .of("p.Service", inFile = manifest)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `flavors in a recorded dimension exclude same module classes`() {
        val answer = ClassAnswers(tree(model("tier")), listOf(declared("p.Service", ":app", "paid")))
            .of("p.Service", inFile = manifest)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `flavors in a recorded dimension exclude consumer scoped edges`() {
        val base = model("tier")
        val scoped = base.copy(
            dependencies = listOf(
                DependencyVariants.dependency(":app", ":lib", DroidModel.sourceSetId(":app", "paid")),
            ),
        )
        val answer = ClassAnswers(tree(scoped), listOf(declared("p.Service", ":lib", "main")))
            .of("p.Service", inFile = manifest)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    private fun model(dimensions: String? = null): BuildModel {
        val base = DroidModel.standard(flavors = listOf("free", "paid"))
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "main") }
        val flavors = listOf("free", "paid").map { name ->
            main.copy(
                id = DroidModel.sourceSetId(":app", name),
                name = name,
                roots = main.roots.map {
                    it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/$name/")))
                },
                variants = base.variants.filter { name in it.flavors }.map { it.id },
            )
        }
        return base.copy(
            sourceSets = base.sourceSets + flavors,
            modules = base.modules.map {
                if (it.id == main.module && dimensions != null) {
                    it.copy(attributes = it.attributes + ("android.flavorDimensions" to dimensions))
                } else {
                    it
                }
            },
        )
    }

    private fun tree(model: BuildModel = model()): SampleTree = SampleTree(
        "droid",
        model = model,
        overrides = mapOf(
            manifest to "<manifest><application><service android:name=\"p.Service\" " +
                "xmlns:android=\"http://schemas.android.com/apk/res/android\"/></application></manifest>",
            layout to "<View value=\"@string/paid_title\"/>",
            "app/src/paid/res/values/strings.xml" to "<resources><string name=\"paid_title\">paid</string></resources>",
        ),
    )
}
