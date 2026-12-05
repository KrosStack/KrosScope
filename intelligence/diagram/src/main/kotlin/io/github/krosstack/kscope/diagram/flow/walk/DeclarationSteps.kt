package io.github.krosstack.kscope.diagram.flow.walk

internal data class DeclarationSteps(
    val steps: List<FlowStep>,
    val outside: List<String>,
    val outsidePosition: StepPosition?,
    val testDoubles: Int,
)
