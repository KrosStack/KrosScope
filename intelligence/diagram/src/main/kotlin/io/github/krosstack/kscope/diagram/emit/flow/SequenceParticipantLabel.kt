package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.SymbolId

internal class SequenceParticipantLabel(private val band: FlowBand, members: List<FlowBox>) {
    private val home = members.first()
    private val identity = (SymbolId(home.homeKey.orEmpty()).identity() as? ParsedSymbolId.Valid)?.identity
    private val descriptor = identity?.descriptor?.segments.orEmpty()
    private val name = when {
        home.homeKind == FlowHomeKind.TYPE && home.symbol != null && home.symbol == home.homeKey -> home.name
        home.homeKind == FlowHomeKind.FILE && members.size == 1 -> FlowReading.name(home)
        else -> home.home ?: FlowReading.name(home)
    }
    private val qualifiers = qualifiers(members.size)
    private val added = mutableSetOf<Qualifier>()
    private var occurrence = 1L

    fun value(qualifier: Qualifier): String = qualifiers[qualifier].orEmpty()

    fun canAdd(qualifier: Qualifier): Boolean = qualifier in qualifiers && qualifier !in added

    fun add(qualifier: Qualifier) {
        if (qualifier in qualifiers) added += qualifier
    }

    fun number(occurrence: Long) {
        this.occurrence = occurrence
    }

    fun text(): String {
        val enclosing = value(Qualifier.ENCLOSING_TYPES).takeIf { Qualifier.ENCLOSING_TYPES in added }
            ?.takeIf { it.isNotEmpty() }?.plus(".").orEmpty()
        val parts = Qualifier.entries.filter { it in added && it != Qualifier.ENCLOSING_TYPES }.map {
            if (it == Qualifier.BAND) FlowReading.band(band) else value(it)
        }.filter { it.isNotEmpty() }
        val suffix = (parts + listOfNotNull(occurrence.takeIf { it > 1 }?.toString())).joinToString(", ")
        return enclosing + name + if (suffix.isEmpty()) "" else " ($suffix)"
    }

    private fun qualifiers(memberCount: Int): Map<Qualifier, String> {
        val local = when (home.homeKind) {
            FlowHomeKind.TYPE -> typeQualifiers()
            FlowHomeKind.FILE -> fileQualifiers(memberCount)
            FlowHomeKind.GENERATOR, null -> emptyMap()
        }
        return mapOf(Qualifier.BAND to band.label) + local + (Qualifier.REPOSITORY to band.repository.orEmpty())
    }

    private fun typeQualifiers(): Map<Qualifier, String> = mapOf(
        Qualifier.ENCLOSING_TYPES to descriptor.filterIsInstance<DescriptorSegment.Type>()
            .dropLast(1).joinToString(".") { it.name },
        Qualifier.PACKAGE to descriptor.filterIsInstance<DescriptorSegment.Namespace>()
            .joinToString(".") { it.name }.ifEmpty { "root package" },
    )

    private fun fileQualifiers(memberCount: Int): Map<Qualifier, String> {
        val path = home.homeKey.orEmpty().substringAfter("//")
        val file = if (memberCount == 1) mapOf(Qualifier.FILE_NAME to path.substringAfterLast('/')) else emptyMap()
        return file + (Qualifier.FOLDER to path.substringBeforeLast('/', "root folder"))
    }

    enum class Qualifier {
        BAND,
        ENCLOSING_TYPES,
        FILE_NAME,
        PACKAGE,
        FOLDER,
        REPOSITORY,
    }
}
