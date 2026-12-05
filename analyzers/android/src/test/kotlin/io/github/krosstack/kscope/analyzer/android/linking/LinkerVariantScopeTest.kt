package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSetId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class LinkerVariantScopeTest : LinkerTestBase() {
    private val releaseManifest = "app/src/release/AndroidManifest.xml"
    private val target = "sample.droid.app.Target"

    private fun dependency(to: String, declaredIn: SourceSetId) = Relationship(
        from = NodeRef.OfModule(DroidModel.moduleId(":app")),
        kind = RelationKind.DEPENDS_ON,
        subKind = null,
        resolution = Resolution.Resolved(NodeRef.OfModule(DroidModel.moduleId(to)), Certainty.EXACT),
        evidenceClass = EvidenceClass.BUILD_MODEL,
        site = null,
        scope = Scope(sourceSet = declaredIn),
    )

    private fun treeWithReleaseSourceSet(): SampleTree {
        val base = DroidModel.standard()
        val debug = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "debug") }
        val release = debug.copy(
            id = DroidModel.sourceSetId(":app", "release"),
            name = "release",
            roots = debug.roots.map {
                it.copy(directory = RepoPath(it.directory.value.replace("/debug/", "/release/")))
            },
            variants = base.variants.filter { it.buildType == "release" }.map { it.id },
        )
        val model = base.copy(
            sourceSets = base.sourceSets + release,
            dependencies = listOf(dependency(":lib", debug.id), dependency(":util", release.id)),
        )
        val manifest = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application android:name=\"$target\"/></manifest>"
        return SampleTree("ui", model = model, overrides = mapOf(releaseManifest to manifest))
    }

    @Test
    fun `a processor class does not hide a class from a compile dependency`() {
        val base = DroidModel.standard()
        val main = DroidModel.sourceSetId(":app", "main")
        val processor = dependency(":lib", main).copy(
            attributes = mapOf("configuration" to "ksp", "gradle.dependency.role" to "processor"),
        )
        val compile = dependency(":util", main).copy(attributes = mapOf("configuration" to "implementation"))
        val manifest = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application android:name=\"$target\"/></manifest>"
        val path = "app/src/main/AndroidManifest.xml"
        val tree = SampleTree(
            "ui",
            model = base.copy(dependencies = listOf(processor, compile)),
            overrides = mapOf(path to manifest),
        )
        val answers = ClassAnswers(tree, listOf(declared(target, ":lib", "main"), declared(target, ":util", "main")))

        assertEquals(":util@main:sample/droid/app/Target#", answers.of(target, inFile = path).targetText())
    }

    @Test
    fun `a class of a dependency that only another variant uses is not the answer`() {
        val answers = ClassAnswers(
            treeWithReleaseSourceSet(),
            listOf(declared(target, ":lib", "main"), declared(target, ":util", "main")),
        )
        val answer = answers.of(target, inFile = releaseManifest)
        assertEquals(":util@main:sample/droid/app/Target#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `a class that each variant gets from another module is found from main`() {
        val mainManifest = "app/src/main/AndroidManifest.xml"
        val base = treeWithReleaseSourceSet()
        val manifest = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application android:name=\"$target\"/></manifest>"
        val tree = SampleTree("ui", model = base.model, overrides = mapOf(mainManifest to manifest))
        val answers = ClassAnswers(tree, listOf(declared(target, ":lib", "main"), declared(target, ":util", "main")))
        val answer = answers.of(target, inFile = mainManifest)
        assertIs<Resolution.Resolved>(answer.resolution)
    }

    @Test
    fun `a definition that only a variant makes does not hide a dependency for main`() {
        val tree = SampleTree(
            "droid",
            overrides = mapOf(
                "app/src/debug/res/values/only_debug.xml" to
                    "<resources><string name=\"lib_title\">debug</string></resources>",
            ),
        )
        val answer = link(tree).answer("string/lib_title", "layout/view_badge.xml")
        assertEquals(":lib@main:android/res/string/lib_title.", answer.target())
        assertEquals(Certainty.PROBABLE, answer.certainty())
    }
}
