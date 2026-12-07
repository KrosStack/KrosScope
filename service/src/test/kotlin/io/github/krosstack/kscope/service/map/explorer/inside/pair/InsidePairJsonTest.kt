package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.inside.InsideNode
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class InsidePairJsonTest {
    @Test
    fun `pair JSON pins from to counts tags rows more and leaves default row fields out`() {
        val answer = ExplorerInsidePair(
            from = "a",
            to = "b",
            counts = listOf("1,052 uses"),
            tags = listOf(RelationTag("undeclared", "No declaration.")),
            rows = listOf(
                InsideRow(
                    InsideNode("x", "file", "X.kt", icon = "file"),
                    InsideNode("y", "file", "Y.kt", icon = "file"),
                    listOf("212 uses"),
                ),
                InsideRow(
                    from = InsideNode("p", "module", ":app", icon = "module"),
                    to = InsideNode("q", "module", ":core", icon = "module"),
                    tags = listOf(RelationTag("tests", "Only tests need it.")),
                ),
            ),
            more = "+12 more",
        )
        val expected = """
            {"from":"a","to":"b","counts":["1,052 uses"],
             "tags":[{"tag":"undeclared","title":"No declaration."}],
             "rows":[{"from":{"node":"x","kind":"file","label":"X.kt","icon":"file"},
                      "to":{"node":"y","kind":"file","label":"Y.kt","icon":"file"},"counts":["212 uses"]},
                     {"from":{"node":"p","kind":"module","label":":app","icon":"module"},
                      "to":{"node":"q","kind":"module","label":":core","icon":"module"},
                      "tags":[{"tag":"tests","title":"Only tests need it."}]}],"more":"+12 more"}
        """.trimIndent()

        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(MapJson.encode(answer)))
        assertEquals("{\"from\":\"a\",\"to\":\"b\"}", MapJson.encode(ExplorerInsidePair("a", "b")))
    }
}
