package org.adhkaar.app.ui.session

import org.junit.Assert.assertEquals
import org.junit.Test

class CountMarkerTest {
    private fun marks(total: Int) = (1..total).filter { countMarker(it, total) }

    @Test
    fun firmClicksMarkTheWayThroughLongCounts() {
        // A hundred: every 25, not the last (it has its own).
        assertEquals(listOf(25, 50, 75), marks(100))
        // Ninety-nine: every 33.
        assertEquals(listOf(33, 66), marks(99))
        // Thirty-three or less: only the end, which already has its own.
        assertEquals(emptyList<Int>(), marks(33))
        assertEquals(emptyList<Int>(), marks(3))
        // Ten: none.
        assertEquals(emptyList<Int>(), marks(10))
    }
}
