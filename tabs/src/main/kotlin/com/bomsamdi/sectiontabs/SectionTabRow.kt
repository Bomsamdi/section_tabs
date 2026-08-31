package com.bomsamdi.sectiontabs

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A ready-made tab bar for a [SectionTabsState].
 *
 * Entirely optional - [SectionTabsState.activeSection] and
 * [SectionTabsState.requestSection] are all you need to drive your own. This is
 * here so the common case is one line.
 */
@Composable
public fun SectionTabRow(
    state: SectionTabsState,
    modifier: Modifier = Modifier,
    edgePadding: androidx.compose.ui.unit.Dp = TabRowDefaults.ScrollableTabRowEdgeStartPadding,
) {
    val titles = state.titles
    if (titles.isEmpty()) return

    // -1 before the first layout; showing nothing selected for one frame is
    // better than pretending the first tab is active before we know.
    val active = state.activeSection.coerceAtLeast(0)

    ScrollableTabRow(
        selectedTabIndex = active,
        modifier = modifier,
        edgePadding = edgePadding,
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = index == active,
                onClick = { state.requestSection(index) },
                text = { Text(title) },
            )
        }
    }
}
