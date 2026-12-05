package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CatalogEntryRangesTest {
    private fun bundleEnd(text: String): Pair<Int, Int> {
        val file = ArtifactRef(RepositoryId("r"), RepoPath("gradle/libs.versions.toml"))
        val catalog = CatalogParser("libs", file, text).parse().catalog
        val range = assertNotNull(catalog.entry(CatalogSection.BUNDLES, "testing")).declaration
        return range.endLine to range.endColumn
    }

    @Test
    fun `a closing bracket in a comment inside a multiline array does not end the entry`() {
        val text = "[libraries]\na = \"x:a:1\"\n[bundles]\ntesting = [\n    # end ]\n    \"a\",\n]\n"

        assertEquals(7 to 2, bundleEnd(text))
    }

    @Test
    fun `an opening bracket in a comment inside a multiline array does not swallow the next entries`() {
        val text = "[libraries]\na = \"x:a:1\"\n[bundles]\ntesting = [\n    # [ open\n    \"a\",\n]\nother = [\"a\"]\n"

        assertEquals(7 to 2, bundleEnd(text))
    }
}
