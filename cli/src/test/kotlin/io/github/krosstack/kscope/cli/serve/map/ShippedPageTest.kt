package io.github.krosstack.kscope.cli.serve.map

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ShippedPageTest {
    private fun resource(name: String): String? =
        ShippedPageTest::class.java.getResource("$DIRECTORY/$name")?.readText()

    private val files: List<String> = checkNotNull(resource("MANIFEST")).lines().filter(String::isNotBlank)

    @Test
    fun `every file the manifest names ships`() {
        files.forEach { assertNotNull(resource(it), it) }
    }

    @Test
    fun `every file in the directory of the page is listed in the manifest`() {
        val manifest = checkNotNull(ShippedPageTest::class.java.getResource("$DIRECTORY/MANIFEST"))
        val shipped = Files.list(Path.of(manifest.toURI()).parent).use { stream ->
            stream.map { it.fileName.toString() }.toList().toSet()
        }
        assertEquals(emptySet(), shipped - files.toSet() - "MANIFEST")
    }

    @Test
    fun `every script a module imports is listed in the manifest`() {
        val imported = files.filter { it.endsWith(".js") }
            .flatMap { name -> IMPORT.findAll(resource(name).orEmpty()).map { it.groupValues[1] } }
            .toSet()
        assertEquals(emptySet(), imported - files.toSet())
    }

    @Test
    fun `every named script import is exported by its target module`() {
        files.filter { it.endsWith(".js") }.forEach { name ->
            SCRIPT_IMPORT.findAll(checkNotNull(resource(name))).forEach { imported ->
                val target = imported.groupValues[2]
                val exports = SCRIPT_EXPORT.findAll(checkNotNull(resource(target))).map { it.groupValues[1] }.toSet()
                val names = imported.groupValues[1].split(',').map { it.substringBefore(" as ").trim() }.toSet()
                assertEquals(emptySet(), names - exports, "$name imports from $target")
            }
        }
    }

    @Test
    fun `every script export is consumed by a static import`() {
        val scripts = files.filter { it.endsWith(".js") }.associateWith { checkNotNull(resource(it)) }
        scripts.forEach { (name, source) ->
            val exports = SCRIPT_EXPORT.findAll(source).map { it.groupValues[1] }.toSet()
            val imports = scripts.values.flatMap { script ->
                SCRIPT_IMPORT.findAll(script).filter { it.groupValues[2] == name }.flatMap { imported ->
                    imported.groupValues[1].split(',').map { it.substringBefore(" as ").trim() }
                }
            }.toSet()
            assertEquals(emptySet(), exports - imports, name)
        }
    }

    @Test
    fun `the page asks for nothing from another host`() {
        files.forEach { name ->
            val addresses = ADDRESS.findAll(resource(name).orEmpty()).map { it.value }.toSet() - SVG_NAMESPACES
            assertTrue(addresses.isEmpty(), "$name names $addresses")
        }
    }

    private companion object {
        const val DIRECTORY = "/io/github/krosstack/kscope/cli/serve/map"
        val IMPORT = Regex("""from "\./([^"]+)"""")
        val SCRIPT_IMPORT = Regex("""import\s*\{([^}]+)}\s*from\s*"\./([^"]+)";""")
        val SCRIPT_EXPORT = Regex("""\bexport\s+(?:async\s+)?(?:function|class|const)\s+(\w+)""")
        val ADDRESS = Regex("""https?://[^\s"'`)]+""")
        val SVG_NAMESPACES = setOf("http://www.w3.org/2000/svg")
    }
}
