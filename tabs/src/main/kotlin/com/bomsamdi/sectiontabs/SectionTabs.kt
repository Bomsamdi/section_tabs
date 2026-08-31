package com.bomsamdi.sectiontabs

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Binds a tab bar to the sections of a lazy list.
 *
 * Compose gives you `TabRow` and it gives you `LazyColumn`, and they know
 * nothing about each other: `Tabs.kt` in Material3 contains no reference to a
 * list or a scroll position. Everything in between - which section the scroll
 * is in, where a section starts, how to get there without the two fighting each
 * other - is what this holds.
 *
 * Create it with [rememberSectionTabsState], declare the list with [section],
 * and read [activeSection] in your tab bar.
 */
public class SectionTabsState internal constructor(
    /** Give this to your `LazyColumn`. */
    public val listState: LazyListState,
    private val scope: CoroutineScope,
    private val triggerFraction: Float,
) {
    /** The section titles, in the order they were declared. */
    public var titles: List<String> by mutableStateOf(emptyList())
        private set

    private var ranges: List<SectionRange> by mutableStateOf(emptyList())

    /**
     * While a tap is scrolling the list, the tab it asked for.
     *
     * Without this the two halves fight: the tap starts a scroll, the scroll
     * moves through the sections in between, and the tab bar walks through them
     * one by one before landing - which looks like a bug and is the reason a
     * naive `derivedStateOf` on the scroll position is not enough.
     */
    private var pending by mutableIntStateOf(NONE)

    /** The section the scroll is in, or -1 before the list has laid out. */
    public val activeSection: Int by derivedStateOf {
        if (pending != NONE) return@derivedStateOf pending

        val info = listState.layoutInfo
        SectionResolver.activeSection(
            sections = ranges,
            visible = info.visibleItemsInfo.map {
                VisibleItem(index = it.index, offset = it.offset, size = it.size)
            },
            viewportStart = info.viewportStartOffset,
            viewportEnd = info.viewportEndOffset,
            triggerFraction = triggerFraction,
            atEnd = isAtEnd(),
        )
    }

    /** True when the list cannot scroll any further towards the end. */
    private fun isAtEnd(): Boolean = !listState.canScrollForward

    /** Scrolls to the start of [index], animating. */
    public suspend fun scrollToSection(index: Int) {
        val range = ranges.getOrNull(index) ?: return
        pending = index
        try {
            listState.animateScrollToItem(range.startIndex)
        } finally {
            pending = NONE
        }
    }

    /** The same, for an `onClick` that cannot suspend. */
    public fun requestSection(index: Int) {
        scope.launch { scrollToSection(index) }
    }

    internal fun record(recorded: List<Pair<String, SectionRange>>) {
        val newTitles = recorded.map { it.first }
        val newRanges = recorded.map { it.second }
        // Only touch state when something actually changed, or every scroll
        // frame would invalidate whatever reads the titles.
        if (newRanges != ranges) ranges = newRanges
        if (newTitles != titles) titles = newTitles
    }

    private companion object {
        const val NONE = -2
    }
}

/**
 * Remembers a [SectionTabsState].
 *
 * [triggerFraction] is how far down the viewport the line sits that decides
 * which section is active. Zero flips the tab as a section's first pixel
 * appears, which is twitchy; a third of the way down flips it once the section
 * has properly arrived.
 */
@Composable
public fun rememberSectionTabsState(
    listState: LazyListState = rememberLazyListState(),
    triggerFraction: Float = 0.33f,
): SectionTabsState {
    val scope = rememberCoroutineScope()
    return remember(listState, scope, triggerFraction) {
        SectionTabsState(listState, scope, triggerFraction)
    }
}

/**
 * Wraps a `LazyColumn` body so each section's item range can be counted.
 *
 * ```kotlin
 * LazyColumn(state = tabs.listState) {
 *     tabs.sectionedItems(this) {
 *         section("Starters") {
 *             item { Header("Starters") }
 *             items(starters) { Dish(it) }
 *         }
 *         section("Mains") { ... }
 *         aside { item { Footer() } }
 *     }
 * }
 * ```
 *
 * The range is counted as the content declares itself, so nothing has to be
 * kept in sync by hand. Adding a row to a section cannot desynchronise the
 * tabs, which is the failure mode of every "pass me the item counts" API.
 */
public fun SectionTabsState.sectionedItems(
    scope: LazyListScope,
    content: SectionedScope.() -> Unit,
) {
    val recorder = RecordingLazyListScope(scope)
    SectionedScope(this, recorder).content()
    record(recorder.recorded)
}

/** The scope [sectionedItems] provides. */
public class SectionedScope internal constructor(
    private val state: SectionTabsState,
    private val recorder: RecordingLazyListScope,
) {
    /** Declares one section. */
    public fun section(title: String, content: LazyListScope.() -> Unit) {
        recorder.beginSection(title)
        recorder.content()
        recorder.endSection()
    }

    /** Items that belong to no section - a footer, a legal notice. */
    public fun aside(content: LazyListScope.() -> Unit) {
        recorder.content()
    }
}

/**
 * A [LazyListScope] that forwards everything and counts as it goes.
 *
 * The count is the only reliable way to know where a section starts: the
 * alternative is asking the caller for item counts, which drift the first time
 * somebody adds a row.
 */
@PublishedApi
internal class RecordingLazyListScope(
    private val delegate: LazyListScope,
) : LazyListScope {

    private var index = 0
    private var sectionStart = 0
    private var sectionTitle: String? = null
    val recorded: MutableList<Pair<String, SectionRange>> = mutableListOf()

    fun beginSection(title: String) {
        sectionTitle = title
        sectionStart = index
    }

    fun endSection() {
        val title = sectionTitle ?: return
        if (index > sectionStart) {
            recorded += title to SectionRange(sectionStart, index)
        }
        sectionTitle = null
    }

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        index += 1
        delegate.item(key, contentType, content)
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        index += count
        delegate.items(count, key, contentType, itemContent)
    }

    @ExperimentalFoundationApi
    override fun stickyHeader(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        index += 1
        @OptIn(ExperimentalFoundationApi::class)
        delegate.stickyHeader(key, contentType, content)
    }
}
