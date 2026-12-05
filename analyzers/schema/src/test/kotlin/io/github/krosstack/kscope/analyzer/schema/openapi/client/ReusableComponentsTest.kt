package io.github.krosstack.kscope.analyzer.schema.openapi.client

import kotlin.test.Test
import kotlin.test.assertEquals

private val reusable = """
    openapi: 3.0.3
    paths:
      /x:
        post:
          operationId: send
          parameters:
            - ${'$'}ref: "#/components/parameters/x~1trace"
          requestBody:
            ${'$'}ref: "#/components/requestBodies/Payload"
          responses:
            "200":
              ${'$'}ref: "#/components/responses/Ok"
    components:
      parameters:
        x/trace:
          name: X-Trace
          in: header
          required: true
          schema: {type: string}
      requestBodies:
        Payload:
          required: true
          content:
            application/json:
              schema: {type: integer, format: int64}
      responses:
        Ok:
          description: Fine.
          content:
            application/json:
              schema: {type: string}
""".trimIndent()

class ReusableComponentsTest {
    private val send = filesOf(reusable).apiClasses().single().functions().single()

    @Test
    fun `a response given as a reference to a reusable response has the type of its schema`() {
        assertEquals("kotlin.String", send.returnType)
    }

    @Test
    fun `a request body given as a reference to a reusable body is a parameter`() {
        assertEquals(true, send.parameters.any { it.written() == "body: kotlin.Long" })
    }

    @Test
    fun `a parameter reference with an encoded slash finds its parameter`() {
        assertEquals(true, send.parameters.any { it.written() == "xTrace: kotlin.String" })
    }
}
