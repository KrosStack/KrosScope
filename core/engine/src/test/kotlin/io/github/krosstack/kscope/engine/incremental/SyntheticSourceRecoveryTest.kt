package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.pipeline.PlannedUnit
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.SyntheticSource
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyntheticSourceRecoveryTest {
    private val producer = ProducerRef("test.sources", "1")
    private val owner = OwnershipUnit(OwnershipKind.MODULE, "app")
    private val other = OwnershipUnit(OwnershipKind.MODULE, "lib")
    private val units = listOf(owner, other).map { PlannedUnit(producer, it, Fingerprint("current")) }
    private val good = SyntheticSource("Good.kt", "kotlin", "class Good", SourceSetId("app@main"), "test")
    private val partial = good.copy(text = "class Partial")
    private val unaffected = good.copy(virtualPath = "Other.kt", sourceSet = SourceSetId("lib@main"))

    @Test
    fun `failed entries retry after reload and retain good sources independently of their fingerprint`() {
        val directory = Files.createTempDirectory("synthesis-cache")
        val file = directory.resolve("sources.json")
        try {
            val cache = SyntheticSourceCache(file)
            cache.remember(producer, units, SynthesisResult(mapOf(owner to listOf(good), other to listOf(unaffected))))
            val changed = units.map { it.copy(fingerprint = Fingerprint("changed")) }
            val failure = SynthesisResult(mapOf(owner to listOf(partial), other to listOf(unaffected)), setOf(owner))
            assertEquals(listOf(good, unaffected), cache.remember(producer, changed, failure))
            assertNull(cache.lookup(producer, changed))
            cache.save(listOf(producer))
            val reloaded = SyntheticSourceCache(file)
            assertNull(reloaded.lookup(producer, changed))
            assertEquals(listOf(good, unaffected), reloaded.remember(producer, changed, failure))
            reloaded.remember(producer, changed, SynthesisResult(mapOf(owner to listOf(good))))
            assertEquals(listOf(good), reloaded.lookup(producer, changed))
        } finally {
            Files.deleteIfExists(file)
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `partial sources are used without good state but never become a cache hit`() {
        val cache = SyntheticSourceCache(null)
        val failure = SynthesisResult(mapOf(owner to listOf(partial)), setOf(owner))
        assertEquals(listOf(partial), cache.remember(producer, units, failure))
        assertNull(cache.lookup(producer, units))
        cache.remember(producer, units, SynthesisResult(mapOf(owner to emptyList())))
        assertEquals(emptyList(), cache.remember(producer, units, failure))
    }

    @Test
    fun `legacy caches without owner associations are discarded`() {
        val directory = Files.createTempDirectory("legacy-synthesis-cache")
        val file = directory.resolve("sources.json")
        try {
            Files.writeString(file, """{"test.sources@1":{"fingerprint":"current","sources":[]}}""")
            val cache = SyntheticSourceCache(file)
            assertNull(cache.lookup(producer, units))
            assertEquals(listOf(good), cache.remember(producer, units, SynthesisResult(mapOf(owner to listOf(good)))))
        } finally {
            Files.deleteIfExists(file)
            Files.deleteIfExists(directory)
        }
    }
}
