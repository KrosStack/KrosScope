package io.github.krosstack.kscope.analyzer.gradle.tooling

import io.github.krosstack.kscope.gradle.model.KscopeModel
import org.gradle.tooling.BuildController
import org.gradle.tooling.model.BuildIdentifier
import org.gradle.tooling.model.DomainObjectSet
import org.gradle.tooling.model.gradle.BasicGradleProject
import org.gradle.tooling.model.gradle.GradleBuild
import java.io.File
import java.lang.reflect.Method
import java.lang.reflect.Proxy

internal class FakeBuild(val name: String) {
    val included = mutableListOf<FakeBuild>()
    val editable = mutableListOf<FakeBuild>()
}

internal class FakeBuilds(root: FakeBuild) {
    val controller: BuildController = proxy { method, arguments ->
        when (method.name) {
            "getBuildModel" -> gradleBuild(root)
            "getModel" -> modelOf(arguments.first() as BasicGradleProject)
            else -> error("unexpected ${method.name}")
        }
    }

    private fun modelOf(project: BasicGradleProject): KscopeModel = object : KscopeModel {
        override val json = "\"${project.name}\""
    }

    private fun gradleBuild(build: FakeBuild): GradleBuild = proxy { method, _ ->
        when (method.name) {
            "getBuildIdentifier" -> identifier(build)
            "getProjects" -> domainSet(listOf(project(build.name)))
            "getIncludedBuilds" -> domainSet(build.included.map(::gradleBuild))
            "getEditableBuilds" -> domainSet(build.editable.map(::gradleBuild))
            else -> error("unexpected ${method.name}")
        }
    }

    private fun identifier(build: FakeBuild): BuildIdentifier = proxy { _, _ -> File(build.name) }

    private fun project(name: String): BasicGradleProject = proxy { method, _ ->
        when (method.name) {
            "getName" -> name
            else -> error("unexpected ${method.name}")
        }
    }

    private fun <T> domainSet(items: List<T>): DomainObjectSet<T> =
        object : java.util.AbstractSet<T>(), DomainObjectSet<T> {
            override val size: Int get() = items.size

            override fun iterator(): MutableIterator<T> = items.toMutableList().iterator()

            override fun getAll(): List<T> = items

            override fun getAt(index: Int): T = items[index]
        }

    private inline fun <reified T> proxy(crossinline handler: (Method, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { instance, method, arguments ->
            when (method.name) {
                "hashCode" -> System.identityHashCode(instance)
                "equals" -> instance === arguments?.firstOrNull()
                else -> handler(method, arguments ?: emptyArray())
            }
        } as T
}
