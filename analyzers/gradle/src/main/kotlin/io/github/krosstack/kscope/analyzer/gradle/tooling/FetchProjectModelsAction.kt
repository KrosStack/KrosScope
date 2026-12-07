package io.github.krosstack.kscope.analyzer.gradle.tooling

import io.github.krosstack.kscope.gradle.model.KscopeModel
import org.gradle.tooling.BuildAction
import org.gradle.tooling.BuildController
import org.gradle.tooling.model.gradle.GradleBuild
import java.io.File
import java.io.Serializable

/**
 * Runs inside the Gradle daemon: asks every project of the build, of the builds it includes and of its `buildSrc`
 * builds for its model and returns the documents as one JSON array. Everything is fetched by one action, so the
 * build is configured once.
 */
internal class FetchProjectModelsAction :
    BuildAction<String>,
    Serializable {
    override fun execute(controller: BuildController): String {
        val builds = linkedMapOf<File, GradleBuild>()
        collect(controller.buildModel, builds)
        return builds.values.flatMap { build -> documentsOf(build, controller) }.joinToString(",", "[", "]")
    }

    private fun collect(build: GradleBuild, builds: MutableMap<File, GradleBuild>) {
        if (builds.putIfAbsent(build.buildIdentifier.rootDir, build) != null) return
        (build.includedBuilds + build.editableBuilds).forEach { collect(it, builds) }
    }

    private fun documentsOf(build: GradleBuild, controller: BuildController): List<String> =
        build.projects.map { controller.getModel(it, KscopeModel::class.java).json }

    private companion object {
        private const val serialVersionUID = 1L
    }
}
