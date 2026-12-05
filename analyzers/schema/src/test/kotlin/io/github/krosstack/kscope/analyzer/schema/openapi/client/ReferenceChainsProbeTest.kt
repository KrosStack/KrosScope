package io.github.krosstack.kscope.analyzer.schema.openapi.client

import kotlin.test.Test
import kotlin.test.assertEquals

class ReferenceChainsProbeTest {
    private val specification = """
        openapi: 3.0.3
        paths:
          /x:
            post:
              operationId: send
              parameters:
                - ${'$'}ref: '#/components/parameters/Alias'
              requestBody:
                ${'$'}ref: '#/components/requestBodies/Alias'
              responses:
                '200':
                  ${'$'}ref: '#/components/responses/Alias'
        components:
          parameters:
            Alias: {${'$'}ref: '#/components/parameters/Trace'}
            Trace: {name: trace, in: header, required: true, schema: {type: string}}
          requestBodies:
            Alias: {${'$'}ref: '#/components/requestBodies/Payload'}
            Payload:
              required: true
              content:
                application/json:
                  schema: {type: integer, format: int64}
          responses:
            Alias: {${'$'}ref: '#/components/responses/Ok'}
            Ok:
              content:
                application/json:
                  schema: {type: string}
    """.trimIndent()

    @Test
    fun `chained reusable responses retain their concrete schema`() {
        val function = filesOf(specification).apiClasses().single().functions().single()

        assertEquals("kotlin.String", function.returnType)
    }

    @Test
    fun `chained parameters and request bodies retain required arguments`() {
        val function = filesOf(specification).apiClasses().single().functions().single()

        assertEquals(listOf("trace: kotlin.String", "body: kotlin.Long"), function.parameters.map { it.written() })
    }

    @Test
    fun `cyclic reusable components have no concrete schema`() {
        val cyclic = specification.replace("responses/Ok", "responses/Alias")
        val function = filesOf(cyclic).apiClasses().single().functions().single()

        assertEquals("kotlin.Unit", function.returnType)
    }
}
