package io.github.krosstack.kscope.service.map.explorer.link

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RowLimitTest {
    @Test
    fun `six and seven rows stay whole while eight show six and empty stays empty`() {
        listOf(0 to 0, 6 to 6, 7 to 7, 8 to 6).forEach { (size, shown) ->
            val rows = List(size) { it }

            assertEquals(rows.take(shown), rows.shownRows(RowLimit.FIRST))
            assertEquals(rows, rows.shownRows(RowLimit.ALL))
        }
    }

    @Test
    fun `more labels count the hidden rows and omit zero`() {
        assertNull(moreRows(0))
        assertEquals("+1 more", moreRows(1))
        assertEquals("+5 more", moreRows(5))
        assertEquals("+14 more", moreRows(14))
        assertEquals("+2,500 more", moreRows(2_500))
    }
}
