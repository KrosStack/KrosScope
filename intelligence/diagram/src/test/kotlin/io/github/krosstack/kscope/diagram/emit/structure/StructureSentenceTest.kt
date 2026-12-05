package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.DiagramKind
import org.junit.jupiter.api.Test
import java.util.Locale
import kotlin.test.assertEquals

internal class StructureSentenceTest {
    private val moduleSentences = listOf(
        StructureSentence.SHORTCUTS to (
            "1 dependency follows from other dependencies and is left out; --all draws it." to
                "2 dependencies follow from other dependencies and are left out; --all draws them."
            ),
        StructureSentence.TEST_ONLY to (
            "1 dependency that only tests declare is left out; --tests draws it." to
                "2 dependencies that only tests declare are left out; --tests draws them."
            ),
        StructureSentence.UNRESOLVED to (
            "1 dependency could not be resolved and is left out; --unresolved draws it." to
                "2 dependencies could not be resolved and are left out; --unresolved draws them."
            ),
        StructureSentence.UNRESOLVED_LIMIT to (
            "1 dependency could not be resolved and is left out." to
                "2 dependencies could not be resolved and are left out."
            ),
        StructureSentence.LIKELY to (
            "1 dependency is likely, not certain; --format json says which." to
                "2 dependencies are likely, not certain; --format json says which."
            ),
        StructureSentence.INSIDE_GROUPS to (
            "1 dependency inside the groups is not drawn; name a group to see it." to
                "2 dependencies inside the groups are not drawn; name a group to see them."
            ),
        StructureSentence.INTO_GROUP to (
            "1 dependency from other modules into this group is not drawn." to
                "2 dependencies from other modules into this group are not drawn."
            ),
        StructureSentence.OUT_OF_GROUP to (
            "1 dependency from this group to other modules is not drawn." to
                "2 dependencies from this group to other modules are not drawn."
            ),
        StructureSentence.LINK_LIMIT to (
            "1 dependency is left out by the limit of 40 lines (--links)." to
                "2 dependencies are left out by the limit of 40 lines (--links)."
            ),
        StructureSentence.CHARACTER_LIMIT to (
            "1 dependency is left out by the limit of 40 characters (--characters)." to
                "2 dependencies are left out by the limit of 40 characters (--characters)."
            ),
        StructureSentence.NODES to (
            "1 module without a drawn dependency is left out with them." to
                "2 modules without a drawn dependency are left out with them."
            ),
        StructureSentence.WITHOUT_NODE to (
            "1 link has an end that is no module: a library, a spec file or a target of another build system." to
                "2 links have an end that is no module: a library, a spec file or a target of another build system."
            ),
        StructureSentence.WITHIN_NODE to ("1 link is inside one module." to "2 links are inside one module."),
    )

    private val componentSentences = listOf(
        StructureSentence.UNRESOLVED to (
            "1 link could not be resolved and is left out; --unresolved draws it." to
                "2 links could not be resolved and are left out; --unresolved draws them."
            ),
        StructureSentence.UNRESOLVED_LIMIT to (
            "1 link could not be resolved and is left out." to
                "2 links could not be resolved and are left out."
            ),
        StructureSentence.LINK_LIMIT to (
            "1 connection is left out by the limit of 2 lines (--links)." to
                "2 connections are left out by the limit of 2 lines (--links)."
            ),
        StructureSentence.CHARACTER_LIMIT to (
            "1 connection is left out by the limit of 2 characters (--characters)." to
                "2 connections are left out by the limit of 2 characters (--characters)."
            ),
        StructureSentence.NODES to (
            "1 repository without a drawn connection is left out with them." to
                "2 repositories without a drawn connection are left out with them."
            ),
        StructureSentence.WITHOUT_NODE to (
            "1 link has an end that is no repository: a library, a spec file or a target of another build system." to
                "2 links have an end that is no repository: " +
                "a library, a spec file or a target of another build system."
            ),
        StructureSentence.WITHIN_NODE to ("1 link is inside one repository." to "2 links are inside one repository."),
    )

    @Test
    fun `every module count sentence agrees at one and two`() {
        moduleSentences.forEach { (sentence, forms) ->
            assertEquals(forms.first, sentence.text(1, limit = 40))
            assertEquals(forms.second, sentence.text(2, limit = 40))
        }
    }

    @Test
    fun `component count sentences use connections links and repositories at one and two`() {
        componentSentences.forEach { (sentence, forms) ->
            assertEquals(forms.first, sentence.text(1, DiagramKind.COMPONENTS, 2))
            assertEquals(forms.second, sentence.text(2, DiagramKind.COMPONENTS, 2))
        }
    }

    @Test
    fun `every key sentence is written once and independent of a count`() {
        val expected = listOf(
            StructureSentence.CYCLE to "Heavy arrow: part of a dependency cycle.",
            StructureSentence.TEST to "Dashed arrow: only tests need it.",
            StructureSentence.SELECTED to "Heavy border: the module you named.",
            StructureSentence.GROUP to
                "A box with a count is a group of modules; \"kscope diagram modules NAME\" opens it.",
            StructureSentence.REASON to
                "Dotted box: dependencies that could not be resolved, with the reason and how many.",
            StructureSentence.LIKELY_KEY to "Dashed arrow: likely, not certain.",
        )
        expected.forEach { (sentence, text) ->
            assertEquals(text, sentence.text(1))
            assertEquals(text, sentence.text(2))
        }
        assertEquals(
            "Heavy border: the repository you named.",
            StructureSentence.SELECTED.text(kind = DiagramKind.COMPONENTS),
        )
    }

    @Test
    fun `nodes left out refer to the number of cut lines rather than the number of nodes`() {
        assertEquals(
            "2 modules without a drawn dependency are left out with it.",
            StructureSentence.NODES.text(2, limit = 1),
        )
        assertEquals(
            "1 module without a drawn dependency is left out with them.",
            StructureSentence.NODES.text(1, limit = 2),
        )
        assertEquals(
            "2 repositories without a drawn connection are left out with it.",
            StructureSentence.NODES.text(2, DiagramKind.COMPONENTS, 1),
        )
    }

    @Test
    fun `thousands and irregular plurals are independent of the default locale`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1,052 dependencies", counted(1_052, "dependency"))
            assertEquals("1,052 repositories", counted(1_052, "repository"))
            assertEquals("1,052 boxes", counted(1_052, "box"))
            assertEquals(
                "2 dependencies are left out by the limit of 2,000 characters (--characters).",
                StructureSentence.CHARACTER_LIMIT.text(2, limit = 2_000),
            )
        } finally {
            Locale.setDefault(saved)
        }
    }
}
