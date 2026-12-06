package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.novel.NovelChapterRef
import tachiyomi.presentation.core.components.BadgeGroup

/** Cover alpha of novels that are already in the library (same idea as the comics browse). */
const val IN_LIBRARY_COVER_ALPHA = 0.34f

/**
 * Same look as the comics "compact grid" item: cover with the title on a gradient at the bottom,
 * badges at the top left and an optional continue-reading button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovelCompactGridItem(
    title: String,
    cover: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    coverAlpha: Float = 1f,
    badgesStart: (@Composable RowScope.() -> Unit)? = null,
    onClickContinueReading: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        MangaCover.Book(
            modifier = Modifier.fillMaxWidth().alpha(coverAlpha),
            data = cover,
        )
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color(0xAA000000),
                    ),
                )
                .padding(
                    start = 8.dp,
                    end = if (onClickContinueReading != null) 40.dp else 8.dp,
                    top = 24.dp,
                    bottom = 8.dp,
                ),
        )
        if (badgesStart != null) {
            BadgeGroup(
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                content = badgesStart,
            )
        }
        if (onClickContinueReading != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .combinedClickable(onClick = onClickContinueReading),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** "Chapter 12" or the chapter title, depending on the display setting of the novel. */
fun chapterDisplayName(chapter: NovelChapterRef, displayMode: Int): String {
    if (displayMode == 1 && chapter.number >= 0f) {
        val n = chapter.number
        val text = if (n % 1f == 0f) n.toInt().toString() else n.toString()
        return "Chapter $text"
    }
    return chapter.name
}

/** Plain click for rows. */
fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
