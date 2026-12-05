package io.github.krosstack.kscope.service.map.edges

import io.github.krosstack.kscope.model.Relationship

/** What the relationships keep for the map, once each has been placed on the tree. */
internal class EdgeTable(val relationships: List<Relationship>, val fromNodes: IntArray, val toNodes: IntArray)
