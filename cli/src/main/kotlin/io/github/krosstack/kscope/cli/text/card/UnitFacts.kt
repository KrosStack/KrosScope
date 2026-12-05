package io.github.krosstack.kscope.cli.text.card

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.UnitNeighbourhood

/** The answers of the service calls that a unit card is made from. */
internal class UnitFacts(
    val node: String,
    val neighbourhood: UnitNeighbourhood,
    val impact: ImpactResult,
    val alternatives: List<Pair<Symbol, String>>,
    val locations: WorkspaceLocations,
)
