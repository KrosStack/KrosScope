package io.github.krosstack.kscope.analyzer.schema.openapi.client

import kotlin.test.Test
import kotlin.test.assertEquals

class NullableReferencesProbeTest {
    private val specification = """
        openapi: 3.0.3
        paths:
          /pets:
            post:
              operationId: send
              requestBody:
                required: true
                content:
                  application/json:
                    schema: {${'$'}ref: '#/components/schemas/Pet'}
        components:
          schemas:
            Pet:
              type: object
              nullable: true
              properties:
                name: {type: string}
            Person:
              required: [owner]
              properties:
                owner: {${'$'}ref: '#/components/schemas/Pet'}
    """.trimIndent()

    @Test
    fun `required referenced properties retain object schema nullability`() {
        val person = filesOf(specification).modelClasses().single { it.name == "Person" }

        assertEquals(listOf("owner: sample.api.models.Pet?"), person.constructor.orEmpty().map { it.written() })
    }

    @Test
    fun `required referenced request bodies retain object schema nullability`() {
        val function = filesOf(specification).apiClasses().single().functions().single()

        assertEquals(listOf("pet: sample.api.models.Pet?"), function.parameters.map { it.written() })
    }

    @Test
    fun `an object type union with null preserves referenced nullability`() {
        val union = specification.replace("type: object", "type: [object, 'null']")
            .replace("nullable: true", "nullable: false")
        val person = filesOf(union).modelClasses().single { it.name == "Person" }

        assertEquals(listOf("owner: sample.api.models.Pet?"), person.constructor.orEmpty().map { it.written() })
    }
}
