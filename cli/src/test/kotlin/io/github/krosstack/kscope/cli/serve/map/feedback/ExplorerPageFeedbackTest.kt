package io.github.krosstack.kscope.cli.serve.map.feedback

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerPageFeedbackTest {
    @Test
    fun `an arrow answer cannot reclaim focus after keyboard navigation`() {
        val source = resource("inside-card.js")
        assertTrue(source.contains("const feedback = pendingFeedback(card, context.signal);"))
        assertTrue(source.contains("if (!current() || !feedback.current()) return;"))
        assertTrue(
            source.contains("if (feedback.active()) card.querySelector(\"button\")?.focus({ preventScroll: true });"),
        )
    }

    @Test
    fun `feedback requires the newest connected request and unchanged user intent`() {
        val source = resource("feedback.js")
        listOf(
            "latest.set(target, request);",
            "!signal.aborted && target.isConnected && latest.get(target) === request",
            "active: () => current() && intent === started",
            "[\"focusin\", \"pointerdown\", \"keydown\", \"input\", \"wheel\"]",
            "document.addEventListener(event, moveOn, { capture: true });",
            "window.addEventListener(\"blur\", moveOn);",
            "window.addEventListener(\"pagehide\", moveOn);",
        ).forEach { rule ->
            assertTrue(source.contains(rule), rule)
        }
        assertTrue(resource("MANIFEST").lineSequence().any { it == "feedback.js" })
    }

    @Test
    fun `expansions keep a late answer closed after the person moves on`() {
        val source = resource("expansion.js")
        assertTrue(source.contains("const feedback = pendingFeedback(button, context.signal);"))
        assertTrue(source.contains("if (!feedback.current()) return;"))
        assertTrue(source.contains("ready(answer, feedback.active());"))
        assertTrue(source.contains("if (follow) show(true);"))
        assertTrue(source.contains("if (feedback.current()) button.disabled = false;"))
    }

    @Test
    fun `picture switches cannot replace details opened while their answer was pending`() {
        listOf("view-inside.js", "view-flow.js").forEach { name ->
            val source = resource(name)
            assertTrue(source.contains("const feedback = pendingFeedback(this.holder, this.context.signal);"), name)
            assertTrue(source.contains("if (!feedback.active()"), name)
            assertTrue(source.contains("if (feedback.active() &&"), name)
            assertTrue(source.contains("if (feedback.current()) button.disabled = false;"), name)
        }
    }

    @Test
    fun `search keeps replies within the current search interaction`() {
        val source = resource("search.js")
        assertTrue(source.contains("const feedback = pendingFeedback(this.host, this.controller.signal);"))
        assertTrue(source.contains("this.show(turn, feedback)"))
        assertTrue(source.contains("input.addEventListener(\"focusin\","))
        assertTrue(source.contains("[\"pointerdown\", \"focusin\"]"))
        assertTrue(source.contains("if (!feedback.active()) return this.close();"))
    }

    @Test
    fun `search failures still replace loading after keyboard navigation`() {
        val failure = resource("search.js").substringAfter("} catch (failure) {").substringBefore("\n  hit(")
        assertTrue(failure.contains("if (!feedback.current() || signal.aborted || turn !== this.turn) return;"))
        assertFalse(failure.contains("feedback.active()"))
        assertTrue(failure.contains("if (this.changed(failure)) return;"))
        assertTrue(failure.contains("problem(this.host, failure, () => this.queue());"))
    }

    @Test
    fun `late navigation only follows the selection while its original interaction is current`() {
        val source = resource("main.js")
        assertTrue(source.contains("this.navigationFeedback = pendingFeedback(byId(\"view\"), signal);"))
        assertTrue(source.contains("const follow = feedback.active();"))
        assertTrue(source.contains("if (follow && focusSubject)"))
        assertTrue(source.contains("if (follow && focusedTab)"))
        assertTrue(source.contains("this.members.show(selection, address.symbol, follow);"))
        assertFalse(source.substringAfter("async draw(draw, context)").contains("scrollTop = 0"))
        assertTrue(resource("tree.js").contains("if (follow) openParents(this.root);"))
        assertTrue(resource("tree.js").contains("if (follow) revealIn(this.host,"))
        assertTrue(resource("members.js").contains("if (follow) revealIn(this.host,"))
    }

    @Test
    fun `a late file selection preserves a member list that the person has scrolled`() {
        val source = resource("members.js")
        assertTrue(source.contains("const scroll = this.node === selection.node || !follow ? this.host.scrollTop : 0;"))
    }
}
