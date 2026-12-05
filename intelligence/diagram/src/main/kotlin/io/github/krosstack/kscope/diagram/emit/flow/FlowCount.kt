package io.github.krosstack.kscope.diagram.emit.flow

internal enum class FlowCount(private val singular: String, private val plural: String) {
    BOX("box", "boxes"),
    CALL("call", "calls"),
    STARTER("starter", "starters"),
    TEST_STARTER("test that starts it", "tests that start it"),
    IMPLEMENTATION("implementation", "implementations"),
    PROPERTY("property", "properties"),
    MEMBER("member function", "member functions"),
    ;

    fun of(count: Int): String = "$count ${if (count == 1) singular else plural}"
}
