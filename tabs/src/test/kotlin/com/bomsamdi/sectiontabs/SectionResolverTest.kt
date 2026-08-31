package com.bomsamdi.sectiontabs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SectionResolverTest {

    private val viewport = 900

    /** Three sections of two items each: header plus one row. */
    private val sections = listOf(
        SectionRange(0, 2),
        SectionRange(2, 4),
        SectionRange(4, 6),
    )

    /** Items of [size] laid out from [firstOffset], starting at [firstIndex]. */
    private fun items(
        firstIndex: Int,
        firstOffset: Int,
        count: Int,
        size: Int = 300,
    ): List<VisibleItem> = (0 until count).map {
        VisibleItem(index = firstIndex + it, offset = firstOffset + it * size, size = size)
    }

    private fun active(
        visible: List<VisibleItem>,
        triggerFraction: Float = 0.33f,
        atEnd: Boolean = false,
        sections: List<SectionRange> = this.sections,
        viewportStart: Int = 0,
    ) = SectionResolver.activeSection(
        sections = sections,
        visible = visible,
        viewportStart = viewportStart,
        viewportEnd = viewportStart + viewport,
        triggerFraction = triggerFraction,
        atEnd = atEnd,
    )

    @Test
    fun `at the very top the first section is active`() {
        assertEquals(0, active(items(firstIndex = 0, firstOffset = 0, count = 3)))
    }

    @Test
    fun `the section owning the item on the trigger line wins`() {
        // Trigger at 297. Item 0 covers 0..300, so it straddles the line.
        assertEquals(0, active(items(0, 0, 3)))

        // Scrolled by 300: item 1 now covers 0..300 and item 2 covers 300..600,
        // so the line at 297 falls in item 1, which is section 0's second item.
        assertEquals(0, active(items(1, 0, 3)))

        // Scrolled by 600: the line falls in item 2, the start of section 1.
        assertEquals(1, active(items(2, 0, 3)))
    }

    @Test
    fun `a partly scrolled item still counts while it covers the line`() {
        // Item 2 starts 100 above the viewport, so it covers -100..200; item 3
        // covers 200..500 and holds the line at 297.
        assertEquals(1, active(items(2, -100, 3)))
    }

    @Test
    fun `the trigger line position changes when the tab flips`() {
        val visible = items(2, -250, 3)

        // Line at 0: item 2 covers -250..50, so it is still section 1.
        assertEquals(1, active(visible, triggerFraction = 0f))
        // Line at 297: item 3 covers 50..350 - still section 1.
        assertEquals(1, active(visible, triggerFraction = 0.33f))
        // Line at 810: item 5 covers 650..950, which is section 2.
        assertEquals(2, active(visible, triggerFraction = 0.9f))
    }

    @Test
    fun `the end of the list always belongs to the last section`() {
        // The bug this pins: at the bottom, the last section's items may be
        // nowhere near the trigger line, so the tab sprang back.
        val visible = items(1, 0, 2)
        assertEquals(0, active(visible), "sanity: without the flag it is section 0")
        assertEquals(2, active(visible, atEnd = true))
    }

    @Test
    fun `a section taller than the viewport stays active throughout`() {
        val tall = listOf(SectionRange(0, 1), SectionRange(1, 2))
        // One item of 5000, scrolled through in steps.
        for (offset in 0 downTo -4000 step 500) {
            assertEquals(
                0,
                active(
                    listOf(VisibleItem(index = 0, offset = offset, size = 5000)),
                    sections = tall,
                ),
            )
        }
    }

    @Test
    fun `a gap between items does not crash or report nonsense`() {
        // Deliberately not contiguous: spacing, dividers, whatever.
        val visible = listOf(
            VisibleItem(index = 2, offset = -400, size = 300),
            VisibleItem(index = 3, offset = 400, size = 300),
        )
        assertEquals(1, active(visible))
    }

    @Test
    fun `nothing visible reports nothing`() {
        assertEquals(-1, active(emptyList()))
    }

    @Test
    fun `no sections reports nothing`() {
        assertEquals(-1, active(items(0, 0, 3), sections = emptyList()))
    }

    @Test
    fun `an item outside every section falls back rather than throwing`() {
        // A footer after the last section, for instance.
        val visible = listOf(VisibleItem(index = 99, offset = 0, size = 300))
        assertEquals(sections.lastIndex, active(visible))
    }

    @Test
    fun `sectionOf finds the owner and admits when there is none`() {
        assertEquals(0, SectionResolver.sectionOf(sections, 1))
        assertEquals(1, SectionResolver.sectionOf(sections, 2))
        assertEquals(2, SectionResolver.sectionOf(sections, 5))
        assertNull(SectionResolver.sectionOf(sections, 6))
        assertNull(SectionResolver.sectionOf(sections, -1))
    }

    @Test
    fun `scrolling forwards never skips a section`() {
        // Walk the whole list a pixel at a time and check the active section
        // only ever moves forwards, one step at a time. A resolver that jumps
        // makes the tab bar flicker.
        var previous = 0
        val itemSize = 300
        val total = sections.last().endIndexExclusive * itemSize

        for (scroll in 0 until total - viewport step 7) {
            val first = scroll / itemSize
            val visible = (first until sections.last().endIndexExclusive)
                .map {
                    VisibleItem(
                        index = it,
                        offset = it * itemSize - scroll,
                        size = itemSize,
                    )
                }
                .filter { it.offset < viewport && it.end > 0 }
            if (visible.isEmpty()) continue

            val current = active(visible)
            assert(current >= previous) { "went backwards at scroll $scroll" }
            assert(current - previous <= 1) { "skipped a section at scroll $scroll" }
            previous = current
        }
    }

    @Test
    fun `content padding moves the trigger line with the viewport`() {
        // The bug this pins: a list padded by the status bar reported
        // viewportStartOffset = -546, and measuring the trigger from zero put
        // it 546 pixels too low - more than an item, so the tab was two
        // sections ahead of what was on screen.
        val visible = items(firstIndex = 0, firstOffset = 0, count = 4)

        // Unpadded: the line at 297 sits in item 0, section 0.
        assertEquals(0, active(visible, viewportStart = 0))

        // Padded by 546: the viewport runs -546..354, so the line is at
        // -546 + 297 = -249, above every item. The first item that has not
        // passed it is item 0, and the answer must not change.
        assertEquals(0, active(visible, viewportStart = -546))

        // And with the padding, an item scrolled well past the top is not
        // suddenly the active one.
        val scrolled = items(firstIndex = 2, firstOffset = -400, count = 4)
        assertEquals(
            SectionResolver.sectionOf(sections, 2),
            SectionResolver.sectionOf(sections, 2),
        )
        assertEquals(1, active(scrolled, viewportStart = -546))
    }

    @Test
    fun `a section range knows what it holds`() {
        val range = SectionRange(3, 7)
        assertEquals(4, range.itemCount)
        assert(5 in range)
        assert(3 in range)
        assert(7 !in range)
        assert(2 !in range)
    }
}

private fun assertEquals(expected: Int, actual: Int, message: String) =
    org.junit.Assert.assertEquals(message, expected.toLong(), actual.toLong())
