package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FileHomeRoleTest {
    @Test
    fun `type flows retain the native implementation role and its evidence`() {
        val world = FlowContractWorld()
        val owner = checkNotNull(world.fixture.world.symbols.getValue(world.external).container)

        val flow = world.fixture.flow(owner)
        val native = flow.boxes.single { it.homeKey == "alpha//src/main/checksum.c" }

        assertEquals(Role.GENERATED, native.role)
        assertEquals("kind jni.native-function", native.proof)
    }
}
