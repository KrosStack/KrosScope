package io.github.krosstack.kscope.service.components

import io.github.krosstack.kscope.service.semantic.OptionalProcessBudget
import io.github.krosstack.kscope.service.semantic.SemanticComponents
import io.github.krosstack.kscope.service.semantic.WorkerSelfTest
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComponentSelfTestAdmissionTest {
    @Test
    fun `an install is not a failure when the self-test was skipped for want of memory`(@TempDir root: Path) {
        val worker = Files.createDirectories(root.resolve("semantic/1"))
        Files.writeString(worker.resolve("placeholder"), "")
        InstalledComponent.write(InstalledComponent("semantic", "1", worker, listOf("placeholder")))
        val source = Files.createDirectories(root.resolve("source"))
        Files.createDirectories(source.resolve("model"))
        Files.writeString(source.resolve("model/model.json"), MODEL)
        Files.writeString(source.resolve("LICENSE"), LICENCE)
        val manifest = ComponentManifest(
            1,
            listOf(entry("semantic", "placeholder", "x"), entry("semantic-model", "model/model.json", MODEL)),
        )
        val spent = OptionalProcessBudget(SemanticComponents.reservations(root), allowanceMebibytes = { 0 })
        val installer = ComponentInstaller(ComponentDirectory(root), manifest, { error("offline") }, spent)

        val result = installer.install(manifest.components.last(), "linux-x64", InstallSource.Directory(source))

        assertIs<InstallResult.Installed>(result)
        assertTrue(result.selfTest.orEmpty().startsWith("Self-test skipped:"), "${result.selfTest}")
    }

    @Test
    fun `a self-test does not start a worker when the machine allowance is spent`(@TempDir root: Path) {
        install(root, "semantic", mapOf("lib/placeholder" to ""))
        install(
            root,
            "semantic-model",
            mapOf(
                "model/model.json" to
                    """{"name":"fake","revision":"test","dimensions":2,"quantization":"int8-dynamic"}""",
            ),
        )
        val directory = ComponentDirectory(root)
        val spent = OptionalProcessBudget(SemanticComponents.reservations(root), allowanceMebibytes = { 0 })

        val check = requireNotNull(WorkerSelfTest(directory, budget = spent).run())

        assertTrue(check.detail.startsWith("Self-test skipped:"), check.detail)
        assertNull(requireNotNull(directory.installed("semantic")).problem)
    }

    private fun entry(name: String, path: String, content: String) = ComponentEntry(
        name,
        "1",
        "Apache-2.0",
        "LICENSE",
        name,
        listOf(file(path, content), file("LICENSE", LICENCE)),
    )

    private fun file(path: String, content: String) = ComponentFile(
        path,
        "any",
        listOf("https://example.test/$path"),
        content.toByteArray().size.toLong(),
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.toByteArray())),
    )

    private fun install(root: Path, name: String, files: Map<String, String>) {
        val target = Files.createDirectories(root.resolve("$name/1"))
        files.forEach { (path, content) ->
            val file = target.resolve(path)
            Files.createDirectories(file.parent)
            Files.writeString(file, content)
        }
        InstalledComponent.write(InstalledComponent(name, "1", target, files.keys.toList()))
    }

    private companion object {
        const val LICENCE = "licence"
        const val MODEL = """{"name":"fake","revision":"test","dimensions":2,"quantization":"int8-dynamic"}"""
    }
}
