package io.github.krosstack.kscope.diagram.flow.walk.starter

import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceLocation
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.TextRange

internal class StarterHubWorld {
    val fixture = FlowWorld()
    val root = fixture.function("hub")
    val callers = (0 until 5_000).map { fixture.function("caller${it.toString().padStart(4, '0')}") }
    val testSource = SourceSetId("alpha//:app@test")

    init {
        fixture.world.sourceSets += SourceSet(
            testSource,
            ModuleId("alpha//:app"),
            "test",
            SourceSetRole.UNIT_TEST,
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            EvidenceClass.BUILD_MODEL,
            Certainty.EXACT,
        )
        val artifact = checkNotNull(fixture.world.symbols.getValue(root).declaration).artifact
        callers.forEachIndexed { index, caller ->
            fixture.call(caller, root)
            val link = fixture.world.relationships.removeLast()
            fixture.world.relationships += link.copy(
                site = SourceLocation(artifact, TextRange(index + 1, 1, index + 1, 2)),
                scope = if (index >= 4_000) Scope(sourceSet = testSource) else Scope(),
            )
        }
    }

    fun flag(index: Int) {
        val id = callers[index]
        fixture.world.symbols[id] = fixture.world.symbols.getValue(id).copy(flags = setOf(SymbolFlag.TEST))
    }

    fun remove(index: Int) {
        fixture.world.symbols.remove(callers[index])
    }

    fun drawn(vararg indices: Int): List<String> = indices.map { callers[it].value }

    fun withoutSite(index: Int) {
        val link = fixture.world.relationships[index]
        fixture.world.relationships[index] = link.copy(site = null)
    }

    fun duplicate(index: Int) {
        fixture.world.relationships += fixture.world.relationships[index]
    }

    fun generated(index: Int): SymbolId {
        val id = callers[index]
        fixture.world.symbols[id] = fixture.world.symbols.getValue(id).copy(declaration = null)
        return id
    }
}
