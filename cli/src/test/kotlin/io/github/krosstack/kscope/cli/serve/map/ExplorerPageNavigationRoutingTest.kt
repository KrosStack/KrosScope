package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerPageNavigationRoutingTest {
    @Test
    fun `a member selection keeps its project file available for navigation`() {
        val tree = resource("tree.js")
        assertTrue(resource("main.js").contains("this.tree.show(selection.node, address.symbol);"))
        assertTrue(tree.contains("show(node, symbol = null)"))
        assertTrue(tree.contains("this.symbol = symbol;"))
        assertTrue(tree.contains("const inert = current && this.symbol == null && (!parent || depth === 0);"))
        assertTrue(tree.contains("if (current && this.symbol == null && parent) this.toggle(node);"))
    }

    @Test
    fun `crowded arrow lanes reserve space beyond the occupied picture`() {
        val source = resource("inside-route.js")
        assertTrue(source.contains("arrow.lane = Math.round(best ? best.x : overflowLane(lanes, width, lo, hi));"))
        assertTrue(source.contains("return lanes.filter((lane) => lane.lo <= hi && lo <= lane.hi)"))
        assertTrue(source.contains("Math.max(right, lane.x + LANE_GAP), width + CLEAR"))
        assertFalse(source.contains("if (!best && free.length > 0)"))
        assertFalse(source.contains("Math.round(best ? best.x : wanted)"))
    }

    @Test
    fun `both picture layouts include overflow lanes in their canvas bounds`() {
        val route = resource("inside-route.js")
        assertTrue(route.contains("export function routingWidth(arrows, width)"))
        assertTrue(route.contains("Math.max(right, (arrow.lane ?? 0) + CLEAR), width"))
        listOf("inside-layout.js", "flow-layout.js").forEach { name ->
            val source = resource(name)
            assertTrue(source.contains("routingWidth"), name)
            assertTrue(source.contains("width: routingWidth(arrows, sizing.width)"), name)
        }
    }

    @Test
    fun `routing keeps parallel click paths apart instead of squeezing lanes`() {
        val source = resource("inside-route.js")
        assertTrue(source.contains("export const TRACK = 16;"))
        assertTrue(source.contains("const LANE_GAP = 16;"))
        assertTrue(source.contains("const apart = LANE_GAP;"))
        assertFalse(source.contains("LANE_GAP / 2"))
        assertTrue(resource("view-inside.css").contains("stroke-width: 14; pointer-events: stroke;"))
    }

    @Test
    fun `facing ports reserve separate click paths across the whole channel`() {
        val source = resource("inside-ports.js")
        assertTrue(source.contains("const PORT_GAP = 16;"))
        assertTrue(source.contains("add(place.band - 1, place, top);"))
        assertTrue(source.contains("add(place.band, place, bottom);"))
        assertTrue(source.contains("xs[i - 1] + PORT_GAP"))
        assertTrue(source.contains("xs[i + 1] - PORT_GAP"))
        assertFalse(source.contains("end.arrow.x1 += aside"))
    }

    @Test
    fun `both layouts widen crowded box edges before placing their ports`() {
        val ports = resource("inside-ports.js")
        assertTrue(ports.contains("export function portWidth(arrows)"))
        assertTrue(ports.contains("(widths[0] ?? 0) + (widths[1] ?? 0) - PORT_GAP"))
        listOf("inside-layout.js", "flow-layout.js").forEach { name ->
            assertTrue(resource(name).contains("portWidth(arrows)"), name)
        }
    }

    @Test
    fun `the missing index notice uses the live server fact before requesting a selection`() {
        val source = resource("main.js")
        val gate = "if (this.live.state.indexed === false) {\n      this.missingIndex();\n      return;\n    }"
        assertTrue(source.contains(gate))
        assertTrue(source.indexOf(gate) < source.indexOf("const wanted = readAddress(snapshot.tree.root.id);"))
        assertTrue(source.contains("Run kscope scan in this workspace to build the index."))
        assertTrue(source.contains("This page updates when the scan finishes."))
        assertTrue(source.contains("text: \"No index yet\""))
    }

    @Test
    fun `the top bar cannot claim an index read or enable search before an index exists`() {
        val source = resource("main.js")
        assertTrue(source.contains("byId(\"search\").disabled = this.live.state.indexed !== true;"))
        assertTrue(
            source.contains(
                "showReadAt(byId(\"read-at\"), this.live.state.indexed ? snapshot.tree.readAt : null);",
            ),
        )
        assertTrue(source.contains("showReadAt(byId(\"read-at\"), null);"))
        assertTrue(resource("live.js").contains(": state?.indexed === false ? \"No index yet\""))
    }

    @Test
    fun `a live index update routes again even when its snapshot has already arrived`() {
        val source = resource("main.js")
        assertTrue(
            source.contains(
                "if (this.snapshot?.version !== String(state.version)) this.refresh();\n      else this.route();",
            ),
        )
        assertTrue(source.contains("if (!this.snapshot || this.refreshing || !this.live.state) return;"))
        assertTrue(resource("live.js").contains("this.onVersion(state);"))
    }

    @Test
    fun `flow measures labels after ports and before tracks are allocated`() {
        val route = resource("inside-route.js")
        val ports = route.indexOf("placePorts([...arrows, ...inner]);")
        val measure = route.indexOf("measureLabels?.();")
        val tracks = route.indexOf("return tracksOf(arrows, routingWidth(arrows, width));")
        assertTrue(ports >= 0 && ports < measure && measure < tracks)
        val flow = resource("flow-layout.js")
        assertTrue(flow.contains("plan(routed, bands, sizing.width, straight, () => {"))
        assertTrue(flow.contains("wordSizing = measureWords(arrows, words, sizing);"))
        assertTrue(flow.contains("arrow.labelWidth = label.offsetWidth;"))
        assertTrue(flow.contains("arrow.t1 *= wordSizing.stride;"))
        assertTrue(flow.contains("arrow.t2 *= wordSizing.stride;"))
    }

    @Test
    fun `tracks reserve the clamped label box as well as the horizontal line`() {
        val route = resource("inside-route.js")
        assertTrue(route.contains("const labelWidth = arrow.labelWidth ?? 0;"))
        assertTrue(route.contains("Math.min(width - labelWidth - 2, middle - labelWidth / 2)"))
        assertTrue(route.contains("lo: Math.min(from, to, labelWidth ? left : middle),"))
        assertTrue(route.contains("hi: Math.max(from, to, labelWidth ? left + labelWidth : middle),"))
        assertTrue(resource("view-flow.js").contains("a[1] === b[1] && (at == null || length > longest)"))
    }
}
