package io.github.krosstack.kscope.service.lookup

import io.github.krosstack.kscope.service.resolveNode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class MemberNodeResolutionTest {
    @Test
    fun `a type prefix selects only the member of that type`() {
        MemberWorkspace.within { scope ->
            assertEquals(listOf("sample.tests.Greeter.greet"), MemberWorkspace.names(scope, "Greeter.greet"))
            assertEquals(listOf("sample.tests.Other.greet"), MemberWorkspace.names(scope, "Other.greet"))
        }
    }

    @Test
    fun `one or two enclosing types select both overloads`() {
        MemberWorkspace.within { scope ->
            val expected = listOf("sample.tests.Outer.Inner.greet", "sample.tests.Outer.Inner.greet")
            assertEquals(expected, MemberWorkspace.names(scope, "Inner.greet"))
            assertEquals(expected, MemberWorkspace.names(scope, "Outer.Inner.greet"))
            assertEquals(2, scope.resolveNode("Outer.Inner.greet").candidates.distinct().size)
        }
    }

    @Test
    fun `an owner must match whole enclosing type names in order`() {
        MemberWorkspace.within { scope ->
            for (query in listOf("Wrong.greet", "Other.Inner.greet", "ner.greet", "Outer.greet")) {
                assertEquals(listOf(query), scope.resolveNode(query).candidates)
            }
        }
    }

    @Test
    fun `qualified and simple names keep their original declarations`() {
        MemberWorkspace.within { scope ->
            assertEquals(listOf("sample.tests.Greeter.shout"), MemberWorkspace.names(scope, "shout"))
            assertEquals(
                listOf("sample.tests.Greeter.greet"),
                MemberWorkspace.names(scope, "sample.tests.Greeter.greet"),
            )
            val id = scope.resolveNode("sample.tests.Greeter.greet").candidates.single()
            assertEquals(listOf(id), scope.resolveNode(id).candidates)
        }
    }

    @Test
    fun `a location in a path with dots keeps its line resolution`() {
        MemberWorkspace.within { scope ->
            assertEquals(
                listOf("sample.tests.Greeter.greet"),
                MemberWorkspace.names(scope, "core/src/main/kotlin/sample/tests/Greeter.kt:4"),
            )
            val missing = "core/src/main/kotlin/sample/tests/Missing.kt:4"
            assertEquals(listOf(missing), scope.resolveNode(missing).candidates)
        }
    }

    @Test
    fun `an extension resolves by the written simple name of its receiver`() {
        MemberWorkspace.within { scope ->
            assertEquals(listOf("sample.tests.onboarding"), MemberWorkspace.names(scope, "Receiver.onboarding"))
            assertEquals(listOf("sample.tests.onboarding"), MemberWorkspace.names(scope, "String.onboarding"))
            assertEquals(listOf("sample.tests.caption"), MemberWorkspace.names(scope, "Receiver.caption"))
            assertEquals(listOf("Wrong.onboarding"), scope.resolveNode("Wrong.onboarding").candidates)
        }
    }

    @Test
    fun `a member extension resolves by its owner and the receiver its title shows`() {
        MemberWorkspace.within { scope ->
            assertEquals(listOf("sample.tests.Holder.run"), MemberWorkspace.names(scope, "Holder.String.run"))
            assertEquals(listOf("sample.tests.Holder.run"), MemberWorkspace.names(scope, "String.run"))
            val shown = listOf("sample.tests.Outer.Inner.shown")
            assertEquals(shown, MemberWorkspace.names(scope, "Inner.String.shown"))
            assertEquals(shown, MemberWorkspace.names(scope, "Outer.Inner.String.shown"))
            for (query in listOf("Other.String.run", "Holder.Int.run", "Outer.String.shown", "Inner.Int.shown")) {
                assertEquals(listOf(query), scope.resolveNode(query).candidates)
            }
        }
    }

    @Test
    fun `display parameter suffixes are not node names`() {
        MemberWorkspace.within { scope ->
            val query = "Inner.greet(Int)"
            assertEquals(listOf(query), scope.resolveNode(query).candidates)
        }
    }

    @Test
    fun `an existing qualified name wins over a displayed member name`() {
        MemberWorkspace.within { scope ->
            Files.writeString(
                scope.workspaceRoot.resolve("other/src/main/kotlin/sample/other/Report.kt"),
                "package Greeter\nfun greet() = Unit\n",
            )
            scope.scan()

            assertEquals(listOf("Greeter.greet"), MemberWorkspace.names(scope, "Greeter.greet"))
        }
    }
}
