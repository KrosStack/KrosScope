package io.github.krosstack.kscope.service.registry

import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ClonedRegistrationTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `registration exceptions keep their identity after the clone is removed`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        Files.writeString(clone.resolve("file.txt"), "content")
        val failure = IOException("registry write failed")

        val thrown = assertFailsWith<IOException> {
            ClonedRegistration(clone).use { checkout -> checkout.register { throw failure } }
        }

        assertSame(failure, thrown)
        assertEquals(false, Files.exists(clone))
    }

    @Test
    fun `unexpected registration failures also remove the clone`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val failure = IllegalStateException("registration failed")

        val thrown = assertFailsWith<IllegalStateException> {
            ClonedRegistration(clone).use { checkout -> checkout.register { throw failure } }
        }

        assertSame(failure, thrown)
        assertEquals(false, Files.exists(clone))
    }

    @Test
    fun `a refused registration is returned after its clone is removed`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val refusal = RegistrationOutcome.Refused(RegistrationOutcome.Reason.NAME_TAKEN, "name taken")

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { refusal } }

        assertEquals(refusal, result)
        assertEquals(false, Files.exists(clone))
    }

    @Test
    fun `a registered clone is retained`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val registered = RegistrationOutcome.Registered(RegisteredCheckout("kit", clone), cloned = true)

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { registered } }

        assertEquals(registered, result)
        assertEquals(true, Files.isDirectory(clone))
    }

    @Test
    fun `an already registered clone is retained`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val registered = RegistrationOutcome.AlreadyRegistered(RegisteredCheckout("kit", clone))

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { registered } }

        assertEquals(registered, result)
        assertEquals(true, Files.isDirectory(clone))
    }

    @Test
    fun `an already removed clone returns the refusal without a cleanup diagnostic`() {
        val clone = root.resolve("missing")
        val refusal = RegistrationOutcome.Refused(RegistrationOutcome.Reason.NAME_TAKEN, "name taken")

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { refusal } }

        assertEquals(refusal, result)
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    fun `a refused clone with a read only file is removed without a cleanup diagnostic`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("readonly.txt"), "content")
        Files.setAttribute(file, "dos:readonly", true)
        val refusal = RegistrationOutcome.Refused(RegistrationOutcome.Reason.NAME_TAKEN, "name taken")

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { refusal } }

        assertEquals(refusal, result)
        assertEquals(false, Files.exists(clone))
    }
}
