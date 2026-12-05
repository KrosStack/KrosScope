package io.github.krosstack.kscope.engine.pipeline

import io.github.krosstack.kscope.engine.FailedUnit
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ReasonCode
import kotlin.test.Test
import kotlin.test.assertEquals

class FailedScanResultTest {
    @Test
    fun `the result names an error-only unit until its successful retry`() {
        val producer = FlakyReferencingProducer()
        TestWorkspace().use { workspace ->
            workspace.seedRepositoryId("test")
            workspace.write("Main.kt", "found-main\n")
            workspace.engine(coreRegistry(producer)).use { engine ->
                val expected = listOf(
                    FailedUnit(
                        producer.descriptor.producer,
                        OwnershipUnit(OwnershipKind.ARTIFACT, "test:Main.kt"),
                        listOf(ReasonCode("fake.failed")),
                    ),
                )
                assertEquals(expected, engine.update().failedUnits)
                assertEquals(expected, engine.update().failedUnits)

                producer.failing = false
                assertEquals(emptyList(), engine.update().failedUnits)
                assertEquals(emptyList(), engine.update().failedUnits)
            }
        }
    }

    @Test
    fun `failed units are listed in owner order`() {
        val producer = FlakyReferencingProducer()
        TestWorkspace().use { workspace ->
            workspace.seedRepositoryId("test")
            workspace.write("Z.kt", "z\n")
            workspace.write("A.kt", "a\n")
            workspace.engine(coreRegistry(producer)).use { engine ->
                assertEquals(listOf("test:A.kt", "test:Z.kt"), engine.update().failedUnits.map { it.owner.key })
            }
        }
    }
}
