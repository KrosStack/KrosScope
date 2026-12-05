package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class VisibilityProbeTest : LinkerTestBase() {
    private val manifest = "app/src/release/AndroidManifest.xml"
    private val target = "p.Service"
    private val layout = "app/src/release/res/layout/screen.xml"

    @Test
    fun `release cannot bind a debug only class`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":app", "debug"))).of(target, inFile = manifest)
        assertEquals(Resolution.Unresolved(target, ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `a debug only class cannot hide a release dependency class`() {
        val answers = ClassAnswers(
            tree(),
            listOf(declared(target, ":app", "debug"), declared(target, ":lib", "main")),
        )
        assertEquals(":lib@main:p/Service#", answers.of(target, inFile = manifest).targetText())
        assertEquals(Certainty.EXACT, answers.of(target, inFile = manifest).certaintyOf())
    }

    @Test
    fun `release cannot resolve a debug only resource`() {
        val answer = link(tree()).answer("string/debug_banner", layout)
        assertEquals(
            Resolution.Unresolved("string/debug_banner", ReasonCode("android.resource.not-found")),
            answer.resolution,
        )
    }

    @Test
    fun `release retains a debug only dependency class as on main`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "debug"))).of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `release retains a debug only dependency resource as on main`() {
        val answer = link(tree()).answer("string/dependency_debug", "app/src/release/res/layout/dependency.xml")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:android/res/string/dependency_debug.", answer.target())
        assertEquals(Certainty.EXACT, answer.certainty())
    }

    @Test
    fun `release cannot bind a unit test class of the same variant`() {
        val base = model()
        val release = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "release") }
        val test = sourceSet(release, "testRelease").copy(role = SourceSetRole.UNIT_TEST)
        val scoped = base.copy(sourceSets = base.sourceSets + test)
        val answer = ClassAnswers(tree(scoped), listOf(declared(target, ":app", "testRelease")))
            .of(target, inFile = manifest)
        assertEquals(Resolution.Unresolved(target, ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `release does not traverse a dependency debug edge`() {
        val base = model()
        val libDebug = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "debug") }
        val scoped = base.copy(
            dependencies = listOf(dependency(":app", ":lib"), dependency(":lib", ":util", libDebug.id)),
        )
        val answer = ClassAnswers(tree(scoped), listOf(declared(target, ":util", "main")))
            .of(target, inFile = manifest)
        assertEquals(Resolution.Unresolved(target, ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    private fun tree(model: BuildModel = model()) = SampleTree(
        "droid",
        model = model,
        overrides = mapOf(
            manifest to "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
                "<application><service android:name=\"$target\"/></application></manifest>",
            layout to "<View value=\"@string/debug_banner\"/>",
            "app/src/release/res/layout/dependency.xml" to "<View value=\"@string/dependency_debug\"/>",
            "lib/src/debug/res/values/strings.xml" to
                "<resources><string name=\"dependency_debug\">debug</string></resources>",
        ),
    )

    private fun model(): BuildModel {
        val base = DroidModel.standard()
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "main") }
        val release = sourceSet(main, "release").copy(
            variants = base.variants.filter { it.buildType == "release" }.map { it.id },
        )
        val libMain = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "main") }
        val libVariants = base.variants.map {
            it.copy(id = VariantId("repo//:lib#variant/${it.name}"), module = libMain.module)
        }
        val libDebug = sourceSet(libMain, "debug").copy(
            variants = libVariants.filter { it.buildType == "debug" }.map { it.id },
        )
        return base.copy(
            sourceSets = base.sourceSets.filter { it.id != libMain.id } + release +
                libMain.copy(variants = libVariants.map { it.id }) + libDebug,
            variants = base.variants + libVariants,
        )
    }

    private fun sourceSet(base: SourceSet, name: String) = base.copy(
        id = SourceSetId("${base.module.value}@$name"),
        name = name,
        roots = base.roots.map {
            it.copy(directory = RepoPath(it.directory.value.replace("/${base.name}/", "/$name/")))
        },
    )

    private fun dependency(from: String, to: String, sourceSet: SourceSetId? = null) = Relationship(
        from = NodeRef.OfModule(DroidModel.moduleId(from)),
        kind = RelationKind.DEPENDS_ON,
        subKind = null,
        resolution = Resolution.Resolved(NodeRef.OfModule(DroidModel.moduleId(to)), Certainty.EXACT),
        evidenceClass = EvidenceClass.BUILD_MODEL,
        site = null,
        scope = Scope(sourceSet = sourceSet),
    )
}
