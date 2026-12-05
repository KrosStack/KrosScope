package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideJsonTest {
    @Test
    fun `inside JSON pins boxes parts loose others arrows chips and optional field names`() {
        val expected = """
            {"node":"w:","mode":"module","declarable":true,
             "boxes":[{"node":"a","kind":"module","label":"app","fact":"2 files",
                       "layer":0,"part":0,"isTestOnly":true,"icon":"module"}],
             "parts":[{"part":0,"members":["a","b"]}],
             "loose":[{"node":"c","kind":"group","label":"core","fact":"3 modules","icon":"group"}],
             "others":[{"node":"root","kind":"root-files","label":"Files at the root","icon":"root-files"}],
             "othersMore":"+4 more","looseTitle":"not connected","othersTitle":"also here",
             "arrows":[{"from":"a","to":"b","set":"test","style":"green","counts":["1 use"],
                        "tags":[{"tag":"tests","title":"Only tests need it."}],
                        "tip":"app \u2192 core \u00b7 1 use \u00b7 tests"}],
             "chips":[{"id":"all","label":"all 17"},
                      {"id":"tests","label":"+4 tests"},{"id":"shortcuts","label":"+11 shortcuts"}]}
        """.trimIndent()

        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(MapJson.encode(example())))
    }

    @Test
    fun `empty picture defaults and optional box fields are omitted`() {
        assertEquals(
            "{\"node\":\"w:\",\"mode\":\"file\",\"declarable\":false}",
            MapJson.encode(ExplorerInside("w:", "file", declarable = false)),
        )
        assertEquals(
            "{\"node\":\"a\",\"kind\":\"library\",\"label\":\"lib\",\"icon\":\"library\"}",
            MapJson.encode(InsideBox("a", "library", "lib", icon = "library")),
        )
        assertEquals("[]", MapJson.encode(emptyList<ExplorerChip>()))
    }

    @Test
    fun `file answer omits titles when both side lists are empty`() {
        val world = RelationsWorld()
        world.symbol(":app", "target")
        val answer = assertNotNull(world.map().explorerInside("f:repo//app/main/target.kt"))

        assertEquals(
            "{\"node\":\"f:repo//app/main/target.kt\",\"mode\":\"file\",\"declarable\":false}",
            MapJson.encode(answer),
        )
    }

    private fun example(): ExplorerInside = ExplorerInside(
        node = "w:",
        mode = "module",
        declarable = true,
        boxes = listOf(
            InsideBox("a", "module", "app", fact = "2 files", layer = 0, part = 0, isTestOnly = true, icon = "module"),
        ),
        parts = listOf(InsidePart(0, listOf("a", "b"))),
        loose = listOf(InsideBox("c", "group", "core", fact = "3 modules", icon = "group")),
        others = listOf(InsideNode("root", "root-files", "Files at the root", icon = "root-files")),
        othersMore = "+4 more",
        looseTitle = "not connected",
        othersTitle = "also here",
        arrows = listOf(
            InsideArrow(
                from = "a",
                to = "b",
                set = "test",
                style = "green",
                counts = listOf("1 use"),
                tags = listOf(RelationTag("tests", "Only tests need it.")),
                tip = "app \u2192 core \u00b7 1 use \u00b7 tests",
            ),
        ),
        chips = listOf(
            ExplorerChip("all", "all 17"),
            ExplorerChip("tests", "+4 tests"),
            ExplorerChip("shortcuts", "+11 shortcuts"),
        ),
    )
}
