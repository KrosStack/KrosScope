package io.github.krosstack.kscope.cli.text

import io.github.krosstack.kscope.cli.text.card.UnitAlternative
import io.github.krosstack.kscope.cli.text.card.UnitCard
import io.github.krosstack.kscope.cli.text.format.DetailLevel
import io.github.krosstack.kscope.cli.text.format.Readings
import io.github.krosstack.kscope.cli.text.format.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnitCardAlternativesTest {
    private val alternatives = (1..12).map {
        UnitAlternative("other$it.Greeter", "class", "lib/src/main/kotlin/Other$it.kt:1")
    }
    private val card = UnitCard(
        subject = "greet.Greeter",
        kind = "class",
        location = "lib/src/main/kotlin/Greeter.kt:1",
        signature = null,
        module = null,
        sourceSet = null,
        declares = null,
        dependsOn = emptyList(),
        referredBy = emptyList(),
        tests = emptyList(),
        impact = "No dependants.",
        alternatives = alternatives,
        pick = "greet.Greeter",
    )

    private fun render(detail: DetailLevel): String = UnitCardText.render(
        card,
        "Greeter",
        ResultFixtures.captured(detail, setOf(Section.ALTERNATIVES)),
        Readings.name("Greeter"),
    )

    @Test
    fun `standard card alternatives stop at ten and count the remainder`() {
        val text = render(DetailLevel.STANDARD)

        assertEquals(10, text.lines().count { it.contains(".kt:1") }, text)
        alternatives.take(10).forEach { assertTrue(text.contains(it.value), text) }
        alternatives.drop(10).forEach { assertFalse(text.contains(it.value), text) }
        assertTrue(text.contains("2 more (use --detail full to list them)"), text)
        assertTrue(text.contains("Other declarations with this name (12)"), text)
    }

    @Test
    fun `full card alternatives list every declaration without a row limit hint`() {
        val text = render(DetailLevel.FULL)

        assertEquals(alternatives.size, text.lines().count { it.contains(".kt:1") }, text)
        alternatives.forEach { assertTrue(text.contains(it.value), text) }
        assertFalse(text.contains("--detail full"), text)
    }

    @Test
    fun `the value column keeps a long symbol id whole on a narrow terminal`() {
        val id = "kotlin lib:src/main/kotlin/First.kt#First#Twin#class kotlin lib:src/main/kotlin/Second.kt#Twin"
        val sameLine = card.copy(alternatives = listOf(UnitAlternative("Twin", "class", id)))

        val text = UnitCardText.render(sameLine, "Twin", ResultFixtures.terminal(80, emphasised = false), "Read it.")

        assertTrue(text.lines().any { it.endsWith(id) }, text)
        assertFalse(text.contains("..."), text)
    }

    @Test
    fun `the suggested commands quote a symbol id as one argument`() {
        val id = "kotlin lib:First.kt#Twin#class"

        val text = UnitCardText.render(card.copy(pick = id), "Twin", ResultFixtures.captured(), "Read it.")

        assertTrue(text.contains("kscope impact '$id' lists"), text)
        assertTrue(text.contains("kscope related '$id' shows"), text)
    }

    @Test
    fun `the suggested commands leave a location unquoted`() {
        val text = UnitCardText.render(
            card.copy(pick = "lib/src/main/kotlin/Greeter.kt:1"),
            "Greeter",
            ResultFixtures.captured(),
            "Read it.",
        )

        assertTrue(text.contains("kscope impact lib/src/main/kotlin/Greeter.kt:1 lists"), text)
        assertTrue(text.contains("kscope related lib/src/main/kotlin/Greeter.kt:1 shows"), text)
    }
}
