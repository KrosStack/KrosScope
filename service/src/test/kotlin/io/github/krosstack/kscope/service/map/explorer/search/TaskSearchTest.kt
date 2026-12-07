package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.task.MAX_TASK_CHARACTERS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TaskSearchTest {
    @Test
    fun `multiword text beyond the task route limit now offers no task entry`() {
        val accepted = "a " + "b".repeat(MAX_TASK_CHARACTERS - 2)

        assertEquals(accepted, taskSearch(accepted)?.q)
        assertNull(taskSearch(accepted + "b"))
        val fixture = ExplorerFixture()
        assertNull(fixture.map(fixture.symbol("topic")).explorerSearch(accepted + "b").task)
    }

    @Test
    fun `only trimmed text containing several whitespace separated words offers a task`() {
        val tasks = mapOf(
            "follow topic" to "follow topic",
            "  follow\t topic\n" to "follow\t topic",
            "follow\n\ttopic" to "follow\n\ttopic",
        )
        tasks.forEach { (typed, query) ->
            assertEquals(TaskSearch("Find the files for this task", query), taskSearch(typed))
        }
        listOf("", " \t\n", "topic", "  topic\t").forEach { assertNull(taskSearch(it), it) }
    }

    @Test
    fun `task suggestion leaves normal search fields unchanged and retains the complete trimmed query`() {
        val fixture = ExplorerFixture()
        val map = fixture.map(fixture.symbol("readTopic"))
        val single = map.explorerSearch("read")
        assertEquals(listOf("readTopic"), single.groups.single().hits.map { it.label })
        assertNull(single.task)
        assertEquals("{}", MapJson.encode(map.explorerSearch(" \t")))
        val query = "read " + "topic".repeat(50)
        val answer = map.explorerSearch(query)
        assertEquals(query, answer.task?.q)
        assertEquals(emptyList(), answer.groups)
        assertEquals(
            TaskSearch("Find the files for this task", "follow topic"),
            map.explorerSearch(" ".repeat(200) + "follow topic").task,
        )
        assertEquals(
            "{\"task\":{\"label\":\"Find the files for this task\",\"q\":\"follow topic\"}}",
            MapJson.encode(map.explorerSearch("  follow topic  ")),
        )
    }
}
