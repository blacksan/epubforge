package com.epubforge.ui.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderScrollTest {
    private fun header() = HeaderScroll().apply { height = 100f }

    @Test fun hidesGoingDownAndReturnsOnAnyScrollUp() {
        val h = header()
        h.onScroll(-500f, 0f)
        assertEquals(-100f, h.offset, 0f)
        h.onScroll(40f, 0f)
        assertEquals(-60f, h.offset, 0f)
        assertEquals(-100f, h.restingOffset(), 0f)
        h.onScroll(30f, 0f)
        assertEquals(0f, h.restingOffset(), 0f)
    }

    @Test fun showsNearTheTopSoThereIsNoGap() {
        val h = header()
        h.onScroll(-80f, 0f)
        assertEquals(-80f, h.offset, 0f)
        assertEquals(0f, h.restingOffset(), 0f)
    }

    @Test fun returnsOverAListThatCannotScroll() {
        val h = header()
        h.onScroll(-500f, 0f)
        h.onScroll(0f, 100f)
        assertEquals(0f, h.offset, 0f)
    }

    @Test fun staysWhenContentDoesNotMoveOrItIsPinned() {
        val h = header()
        h.onScroll(0f, -300f)
        assertEquals(0f, h.offset, 0f)
        h.pinned = true
        h.onScroll(-300f, 0f)
        assertEquals(0f, h.offset, 0f)
    }
}
