package com.bomsamdi.sectiontabs

/**
 * Where one section lives in a lazy list, as a range of item indices.
 *
 * Half open, like every range in Kotlin: [startIndex] is the section's first
 * item and [endIndexExclusive] is the first item that is no longer in it.
 */
public data class SectionRange(
    public val startIndex: Int,
    public val endIndexExclusive: Int,
) {
    init {
        require(startIndex >= 0) { "an item index cannot be negative" }
        require(endIndexExclusive > startIndex) { "a section needs at least one item" }
    }

    public val itemCount: Int get() = endIndexExclusive - startIndex

    public operator fun contains(itemIndex: Int): Boolean =
        itemIndex in startIndex until endIndexExclusive
}

/**
 * One item the list is currently showing.
 *
 * A plain copy of what `LazyListItemInfo` reports, so the logic that decides
 * which tab is active can be tested on the JVM without a composition, a
 * viewport or a frame clock.
 */
public data class VisibleItem(
    public val index: Int,
    /** Distance from the start of the viewport; negative once scrolled past. */
    public val offset: Int,
    public val size: Int,
) {
    public val end: Int get() = offset + size
}

/**
 * Decides which section a scroll position is "in".
 *
 * This is the whole idea of the library, and it is deliberately a pure
 * function: no `LazyListState`, no composition, no clock. Everything the
 * decision needs is passed in, which is why it can be tested against awkward
 * cases - a section shorter than the viewport, a section taller than the
 * screen, the very top and the very bottom - instead of being eyeballed on a
 * device.
 */
public object SectionResolver {

    /**
     * The index into [sections] that owns the item crossing the trigger line,
     * or -1 when nothing is visible.
     *
     * The trigger line sits [triggerFraction] of the way down the viewport.
     * Zero puts it at the very top, which makes the tab change the instant a
     * new section's first pixel appears - technically correct and, in practice,
     * twitchy. A third of the way down is the usual choice: the tab changes
     * when the new section has properly arrived.
     *
     * The viewport is given as [viewportStart] and [viewportEnd] rather than a
     * size, on purpose. With content padding the start is **negative** - a list
     * padded by the status bar reported -546 - and measuring the trigger from
     * zero instead put it 546 pixels too low, which is more than an item. Two
     * numbers cannot be misread the way one can.
     *
     * The **last** section is special. Its final item may be nowhere near the
     * trigger line when the list is scrolled to the bottom, because there is
     * nothing left to scroll; without the check for that, tapping the last tab
     * scrolls the list and the tab springs back to the previous section.
     */
    public fun activeSection(
        sections: List<SectionRange>,
        visible: List<VisibleItem>,
        viewportStart: Int,
        viewportEnd: Int,
        triggerFraction: Float = 0.33f,
        atEnd: Boolean = false,
    ): Int {
        if (sections.isEmpty() || visible.isEmpty()) return -1
        if (atEnd) return sections.lastIndex

        val trigger = viewportStart +
            ((viewportEnd - viewportStart) * triggerFraction).toInt()

        // The item that straddles the trigger line, if any.
        val straddling = visible.firstOrNull { trigger in it.offset until it.end }
        if (straddling != null) {
            sectionOf(sections, straddling.index)?.let { return it }
        }

        // Nothing straddles it - a gap between items, or the line is above the
        // first item because the list is at the very top. Fall back to the
        // first item that has not yet passed the line.
        val next = visible.firstOrNull { it.end > trigger } ?: visible.last()
        return sectionOf(sections, next.index) ?: sections.lastIndex
    }

    /** Which section owns [itemIndex], or null when none does. */
    public fun sectionOf(sections: List<SectionRange>, itemIndex: Int): Int? {
        val found = sections.indexOfFirst { itemIndex in it }
        return if (found == -1) null else found
    }
}
