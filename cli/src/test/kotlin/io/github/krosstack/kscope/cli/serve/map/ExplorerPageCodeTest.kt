package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.files
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.withoutComments
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerPageCodeTest {
    @Test
    fun `page files contain no executable markup or dynamic code`() {
        files.forEach { name ->
            val source = resource(name)
            FORBIDDEN.forEach { pattern ->
                assertFalse(pattern.containsMatchIn(source), "$name contains $pattern")
            }
            if (name.endsWith(".js")) {
                assertFalse(DYNAMIC_IMPORT.containsMatchIn(withoutComments(source)), "$name contains a dynamic import")
            }
        }
    }

    @Test
    fun `dynamic import checker sees through comments and preserves quoted slashes`() {
        listOf("import/* comment */('./module.js')", "import // comment\n ('./module.js')").forEach { source ->
            assertTrue(DYNAMIC_IMPORT.containsMatchIn(withoutComments(source)), source)
        }
        val quoted = """const text = "// keep"; const other = '/* keep */'; const template = `// keep`;"""
        assertEquals(quoted, withoutComments(quoted))
        val interpolation = """`value ${'$'}{import/* comment */('./module.js')}`"""
        assertTrue(DYNAMIC_IMPORT.containsMatchIn(withoutComments(interpolation)))
        assertFalse(DYNAMIC_IMPORT.containsMatchIn(withoutComments("/* import('hidden') */ // import('hidden')")))
    }

    @Test
    fun `unfinished picture bodies cannot ship`() {
        files.forEach { name ->
            assertFalse(resource(name).contains("// PART"), "$name is unfinished")
        }
    }

    @Test
    fun `the entry page loads every stylesheet and the main module`() {
        val html = resource("index.html")
        val styles = STYLESHEET.findAll(html).map { it.groupValues[1] }.toSet()
        assertEquals(files.filter { it.endsWith(".css") }.toSet(), styles)
        assertTrue(MAIN_MODULE.containsMatchIn(html))
    }

    @Test
    fun `every server tab has a statically registered view`() {
        val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve(TABS_SOURCE)) }
        val tabs = Files.readString(root.resolve(TABS_SOURCE))
        val flowTabs = Files.readString(root.resolve(FLOW_TABS_SOURCE))
        val offered = TAB_ADD.findAll(tabs).map { it.groupValues[1] }.toSet() +
            TAB_LIST.findAll(flowTabs).flatMap { list ->
                STRING.findAll(list.groupValues[1]).map { it.groupValues[1] }
            }.toSet()
        val registered = VIEW.findAll(resource("main.js")).map { it.groupValues[1] }.toSet()
        assertTrue(offered.isNotEmpty(), "No server tab identifiers were read")
        assertEquals(emptySet(), offered - registered)
    }

    @Test
    fun `task declaration expansion finds the file across every returned group`() {
        val source = resource("view-tasks.js")
        assertTrue(source.contains(".flatMap((candidate) => candidate.rows ?? [])"))
        assertTrue(source.contains(".find((candidate) => candidate.node === row.node)"))
        assertFalse(source.contains("candidate.module === group.module"))
        assertFalse(source.contains("candidate.repository === group.repository"))
    }

    @Test
    fun `expansions never recover groups by their shown names`() {
        listOf("view-affects.js", "view-uses.js", "view-hierarchy.js", "view-inside.js", "search.js", "expansion.js")
            .forEach { name ->
                val source = resource(name)
                val comparisons = listOf("candidate.module ===", "candidate.repository ===", "candidate.title ===")
                comparisons.forEach { comparison ->
                    assertFalse(source.contains(comparison), "$name uses $comparison")
                }
            }
        assertTrue(resource("search.js").contains("return complete.groups?.[index]"))
        assertTrue(resource("view-affects.js").contains("candidate.node === group.node"))
    }

    @Test
    fun `arrow ports can shrink spacing to the available box edge`() {
        val source = resource("inside-ports.js")
        assertTrue(source.contains("const gap = Math.min(22, (hi - lo) / Math.max(1, ends.length - 1));"))
        assertFalse(source.contains("Math.max(12"))
    }

    @Test
    fun `pictures keep their routing fault diagnostics`() {
        assertTrue(resource("view-inside.js").contains("this.canvas.dataset.faults = String(count)"))
        assertTrue(resource("view-flow.js").contains("canvas.dataset.faults = String(faults(layout.arrows"))
    }

    @Test
    fun `search has no refresh and local declarations stay private`() {
        assertFalse(Regex("""\brefresh\s*\(""").containsMatchIn(resource("search.js")))
        assertFalse(resource("address.js").contains("export function lastTrail"))
        assertFalse(resource("api.js").contains("export class RequestFailure"))
    }

    private companion object {
        const val EXPLORER = "service/src/main/kotlin/io/github/krosstack/kscope/service/map/explorer"
        const val TABS_SOURCE = "$EXPLORER/selection/SelectionTabs.kt"
        const val FLOW_TABS_SOURCE = "$EXPLORER/declaration/DeclarationKinds.kt"
        val FORBIDDEN = listOf(
            Regex(
                """innerHTML|outerHTML|insertAdjacentHTML|\bdocument\s*\.\s*write\b|""" +
                    """\beval\s*\(|\bnew\s+Function\b""",
            ),
            Regex("""\bsrcdoc\b""", RegexOption.IGNORE_CASE),
            Regex("""setAttribute\s*\(\s*["']style["']""", RegexOption.IGNORE_CASE),
            Regex("""<[^>]+\sstyle\s*=""", RegexOption.IGNORE_CASE),
            Regex("""<[^>]+\son[a-z]+\s*=""", RegexOption.IGNORE_CASE),
            Regex("""<\s*style\b""", RegexOption.IGNORE_CASE),
            Regex("""<script\b(?![^>]*\bsrc\s*=)""", RegexOption.IGNORE_CASE),
        )
        val DYNAMIC_IMPORT = Regex("""\bimport\s*\(""")
        val STYLESHEET = Regex("""<link\s+rel="stylesheet"\s+href="app/([^"]+)"""")
        val MAIN_MODULE = Regex("""<script\s+type="module"\s+src="app/main\.js"\s*>\s*</script>""")
        val TAB_ADD = Regex("""\badd\("([a-z-]+)"\)""")
        val TAB_LIST = Regex("""\blistOf\(([^)]*)\)""")
        val STRING = Regex(""""([a-z-]+)"""")
        val VIEW = Regex("""^\s*"([a-z-]+)":\s*draw[A-Z]\w*,?\s*$""", RegexOption.MULTILINE)
    }
}
