package com.euthopiar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.ui.theme.rememberAdaptiveHorizontalPadding
import com.euthopiar.ui.theme.rememberWindowDimensions

/**
 * Modern Apple TV / Netflix-style Content Row with scale-aware poster gaps and rail rhythm.
 */
@Composable
fun ContentRow(
    row: CatalogRow,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    sectionLabelStyle: com.euthopiar.data.preferences.SectionLabelStyle = com.euthopiar.data.preferences.SectionLabelStyle.AccentBar,
    onItemLongClick: ((MediaItem) -> Unit)? = null,
    onSeeAllClick: (() -> Unit)? = null
) {
    if (row.items.isEmpty()) return

    val windowDimensions = rememberWindowDimensions()
    val scaleMode = LocalCardScaleMode.current
    val horizontalGap = CardDimensions.posterGap(scaleMode)
    val bottomPadding = CardDimensions.railBottomSpacing(scaleMode)

    val rowListState = androidx.compose.runtime.saveable.rememberSaveable(
        row.title,
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) {
        androidx.compose.foundation.lazy.LazyListState()
    }

    val localizedHeader = com.euthopiar.ui.home.rememberLocalizedCatalogHeader(row)
    val displayItems = androidx.compose.runtime.remember(row.items) {
        row.items.distinctBy { item -> "${item.type.name}_${item.id}_${item.provider ?: ""}" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
    ) {
        SectionHeader(
            title = localizedHeader.title,
            style = sectionLabelStyle,
            subtitle = localizedHeader.subtitle,
            eyebrow = localizedHeader.eyebrow,
            onSeeAll = onSeeAllClick
        )

        LazyRow(
            state = rowListState,
            contentPadding = rememberAdaptiveHorizontalPadding(
                baseStart = windowDimensions.horizontalMargin,
                baseEnd = windowDimensions.horizontalMargin
            ),
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = displayItems,
                key = { _, item -> "${item.type.name}_${item.id}_${item.provider ?: ""}" },
                contentType = { _, _ -> "media_card" }
            ) { _, item ->
                MediaCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = onItemLongClick?.let { { it(item) } }
                )
            }
        }
    }
}
