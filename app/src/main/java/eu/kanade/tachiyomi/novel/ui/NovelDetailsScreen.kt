package eu.kanade.tachiyomi.novel.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterHeader
import eu.kanade.presentation.manga.components.DotSeparatorText
import eu.kanade.presentation.manga.components.MangaBottomActionMenu
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelChapterSort
import eu.kanade.tachiyomi.novel.NovelDetails
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelMeta
import eu.kanade.tachiyomi.novel.NovelRepository
import eu.kanade.tachiyomi.novel.NovelState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.secondaryItemAlpha
import tachiyomi.presentation.core.util.selectedBackground
import tachiyomi.presentation.core.util.shouldExpandFAB

/** Novel page, laid out like the comics manga screen: info, library button, chapters with filter / sort. */
class NovelDetailsScreen(
    private val siteId: String,
    private val url: String,
    private val title: String,
    private val cover: String?,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        var meta by remember { mutableStateOf<NovelMeta?>(null) }
        var refreshing by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        val selected = remember { mutableStateListOf<String>() }

        val states by NovelRepository.statesFlow().collectAsState(initial = NovelRepository.states())
        val state = states.firstOrNull { it.url == url } ?: NovelState(siteId, url, title, cover)

        val details = meta?.details
        val shownTitle = details?.title?.takeIf { it.isNotBlank() } ?: title
        val shownCover = details?.cover ?: cover
        val novel = NovelItem(siteId, url, shownTitle, shownCover)
        val siteName = remember { NovelRepository.site(siteId)?.name.orEmpty() }

        fun refresh() {
            scope.launch {
                refreshing = true
                failed = false
                try {
                    val (d, list) = NovelRepository.scraper(siteId).load(url)
                    val loaded = NovelMeta(d, list)
                    NovelRepository.saveMeta(url, loaded)
                    NovelRepository.chapterLists[url] = list
                    meta = loaded
                    val counted = NovelItem(siteId, url, d.title.ifBlank { title }, d.cover ?: cover)
                    NovelRepository.setChapterCount(counted, list.size)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                } finally {
                    refreshing = false
                }
            }
        }

        // show the saved page at once, then update it from the site
        LaunchedEffect(url) {
            NovelRepository.cachedMeta(url)?.let {
                meta = it
                NovelRepository.chapterLists[url] = it.chapters
            }
            refresh()
        }

        BackHandler(enabled = selected.isNotEmpty()) { selected.clear() }

        // chapters in source order (first chapter first)
        val chapters = meta?.chapters.orEmpty()

        // the list the person sees: filters, then sort
        val displayChapters = remember(
            chapters,
            state.sorting,
            state.descending,
            state.unreadFilter,
            state.bookmarkedFilter,
            state.readUrls,
            state.bookmarkedUrls,
        ) {
            var list = chapters.withIndex().toList()
            list = when (state.unreadFilter) {
                1 -> list.filter { it.value.url !in state.readUrls }
                2 -> list.filter { it.value.url in state.readUrls }
                else -> list
            }
            list = when (state.bookmarkedFilter) {
                1 -> list.filter { it.value.url in state.bookmarkedUrls }
                2 -> list.filter { it.value.url !in state.bookmarkedUrls }
                else -> list
            }
            val sorted = when (state.sorting) {
                NovelChapterSort.NUMBER -> list.sortedBy {
                    if (it.value.number >= 0f) it.value.number else it.index.toFloat()
                }
                NovelChapterSort.UPLOAD_DATE -> list.sortedBy { it.value.dateUpload }
                NovelChapterSort.ALPHABET -> list.sortedBy { it.value.name.lowercase() }
                else -> list
            }.map { it.value }
            if (state.descending) sorted.reversed() else sorted
        }

        val nextUnread = chapters.firstOrNull { it.url !in state.readUrls }
        val isReading = chapters.any { it.url in state.readUrls }
        val listState = rememberLazyListState()

        fun toggleSelect(chapterUrl: String) {
            if (chapterUrl in selected) selected.remove(chapterUrl) else selected.add(chapterUrl)
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = shownTitle,
                    navigateUp = navigator::pop,
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_filter),
                                    icon = Icons.Outlined.FilterList,
                                    iconTint = if (state.unreadFilter != 0 || state.bookmarkedFilter != 0) {
                                        MaterialTheme.colorScheme.active
                                    } else {
                                        null
                                    },
                                    onClick = { showSettings = true },
                                ),
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_webview_refresh),
                                    onClick = { refresh() },
                                ),
                            ),
                        )
                    },
                    actionModeCounter = selected.size,
                    onCancelActionMode = { selected.clear() },
                    actionModeActions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_all),
                                    icon = Icons.Outlined.SelectAll,
                                    onClick = {
                                        selected.clear()
                                        selected.addAll(displayChapters.map { it.url })
                                    },
                                ),
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_select_inverse),
                                    icon = Icons.Outlined.FlipToBack,
                                    onClick = {
                                        val inverted = displayChapters.map { it.url }.filterNot { it in selected }
                                        selected.clear()
                                        selected.addAll(inverted)
                                    },
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                val picked = displayChapters.filter { it.url in selected }
                MangaBottomActionMenu(
                    visible = selected.isNotEmpty(),
                    onBookmarkClicked = {
                        NovelRepository.setBookmarked(novel, selected.toList(), true)
                        selected.clear()
                    }.takeIf { picked.any { it.url !in state.bookmarkedUrls } },
                    onRemoveBookmarkClicked = {
                        NovelRepository.setBookmarked(novel, selected.toList(), false)
                        selected.clear()
                    }.takeIf { picked.isNotEmpty() && picked.all { it.url in state.bookmarkedUrls } },
                    onMarkAsReadClicked = {
                        NovelRepository.setRead(novel, selected.toList(), true)
                        selected.clear()
                    }.takeIf { picked.any { it.url !in state.readUrls } },
                    onMarkAsUnreadClicked = {
                        NovelRepository.setRead(novel, selected.toList(), false)
                        selected.clear()
                    }.takeIf { picked.any { it.url in state.readUrls } },
                    onMarkPreviousAsReadClicked = {
                        val index = chapters.indexOfFirst { it.url == selected.firstOrNull() }
                        if (index > 0) {
                            NovelRepository.setRead(novel, chapters.take(index).map { it.url }, true)
                        }
                        selected.clear()
                    }.takeIf { selected.size == 1 },
                )
            },
            floatingActionButton = {
                SmallExtendedFloatingActionButton(
                    text = {
                        Text(
                            text = stringResource(if (isReading) MR.strings.action_resume else MR.strings.action_start),
                        )
                    },
                    icon = { Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null) },
                    onClick = { nextUnread?.let { navigator.push(NovelChapterScreen(siteId, url, it.url)) } },
                    expanded = listState.shouldExpandFAB(),
                    modifier = Modifier.animateFloatingActionButton(
                        visible = nextUnread != null && selected.isEmpty(),
                        alignment = Alignment.BottomEnd,
                    ),
                )
            },
        ) { contentPadding ->
            PullRefresh(
                refreshing = refreshing,
                enabled = selected.isEmpty(),
                onRefresh = { refresh() },
                indicatorPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding(),
                        bottom = contentPadding.calculateBottomPadding() + 88.dp,
                    ),
                ) {
                    item(key = "info") {
                        NovelInfoBox(
                            title = shownTitle,
                            cover = shownCover,
                            author = details?.author.orEmpty(),
                            status = details?.status ?: 0,
                            siteName = siteName,
                        )
                    }
                    item(key = "actions") {
                        Row(modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
                            ActionButton(
                                title = stringResource(
                                    if (state.inLibrary) MR.strings.in_library else MR.strings.add_to_library,
                                ),
                                icon = if (state.inLibrary) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                color = if (state.inLibrary) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
                                },
                                onClick = { NovelRepository.toggleLibrary(novel) },
                            )
                            ActionButton(
                                title = stringResource(MR.strings.action_web_view),
                                icon = Icons.Outlined.Public,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                },
                            )
                        }
                    }
                    item(key = "description") {
                        NovelDescription(details = details)
                    }
                    item(key = "header") {
                        ChapterHeader(
                            enabled = true,
                            chapterCount = if (meta == null) null else displayChapters.size,
                            missingChapterCount = 0,
                            onClick = { showSettings = true },
                        )
                    }

                    if (meta == null) {
                        item(key = "state") {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                if (failed) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(stringResource(SYMR.strings.novel_load_failed))
                                        TextButton(onClick = { refresh() }) {
                                            Text(stringResource(MR.strings.action_retry))
                                        }
                                    }
                                } else {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }

                    items(displayChapters, key = { it.url }) { chapter ->
                        NovelChapterListItem(
                            title = chapterDisplayName(chapter, state.displayMode),
                            date = chapter.dateUpload.takeIf { it > 0L }?.let { relativeDateText(it) },
                            read = chapter.url in state.readUrls,
                            bookmark = chapter.url in state.bookmarkedUrls,
                            selected = chapter.url in selected,
                            onLongClick = { toggleSelect(chapter.url) },
                            onClick = {
                                if (selected.isNotEmpty()) {
                                    toggleSelect(chapter.url)
                                } else {
                                    navigator.push(NovelChapterScreen(siteId, url, chapter.url))
                                }
                            },
                        )
                    }
                }
            }
        }

        if (showSettings) {
            ChapterSettingsDialog(
                state = state,
                onDismissRequest = { showSettings = false },
                onChange = { change -> NovelRepository.edit(novel, change) },
            )
        }
    }
}

// region header

@Composable
private fun NovelInfoBox(
    title: String,
    cover: String?,
    author: String,
    status: Int,
    siteName: String,
) {
    val background = MaterialTheme.colorScheme.background
    Box {
        // blurred cover as the backdrop, fading into the background
        AsyncImage(
            model = cover,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .drawWithContent {
                    drawContent()
                    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, background)))
                }
                .blur(4.dp)
                .alpha(0.2f),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MangaCover.Book(
                modifier = Modifier.sizeIn(maxWidth = 100.dp).align(Alignment.Top),
                data = cover,
                contentDescription = stringResource(MR.strings.manga_cover),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title.ifBlank { stringResource(MR.strings.unknown_title) },
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.secondaryItemAlpha(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = author.ifBlank { stringResource(MR.strings.unknown_author) },
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.secondaryItemAlpha(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = when (status) {
                            1 -> Icons.Outlined.Schedule
                            2 -> Icons.Outlined.DoneAll
                            6 -> Icons.Outlined.Pause
                            5 -> Icons.Outlined.Close
                            else -> Icons.Outlined.Block
                        },
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp).size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            when (status) {
                                1 -> MR.strings.ongoing
                                2 -> MR.strings.completed
                                6 -> MR.strings.on_hiatus
                                5 -> MR.strings.cancelled
                                else -> MR.strings.unknown
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    DotSeparatorText()
                    Text(
                        text = siteName,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.ActionButton(
    title: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, modifier = Modifier.weight(1f)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(text = title, color = color, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun NovelDescription(details: NovelDetails?) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val description = details?.description?.takeIf { it.isNotBlank() }
        ?: stringResource(MR.strings.description_placeholder)
    Column {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .padding(horizontal = 16.dp)
                .animateContentSize()
                .clickableNoIndication { expanded = !expanded },
        ) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.secondaryItemAlpha(),
            )
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(MR.strings.manga_info_expand),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        val genres = details?.genres.orEmpty()
        if (genres.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                items(genres) { tag ->
                    SuggestionChip(
                        onClick = {},
                        label = { Text(text = tag, style = MaterialTheme.typography.bodySmall, maxLines = 1) },
                    )
                }
            }
        }
    }
}

// endregion

// region chapters

/** Same look as the comics chapter row: unread dot, bookmark icon, dimmed when read, selection highlight. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NovelChapterListItem(
    title: String,
    date: String?,
    read: Boolean,
    bookmark: Boolean,
    selected: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .selectedBackground(selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!read) {
                    Icon(
                        imageVector = Icons.Filled.Circle,
                        contentDescription = stringResource(MR.strings.unread),
                        modifier = Modifier.height(8.dp).padding(end = 4.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                if (bookmark) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = LocalContentColor.current.copy(alpha = if (read) DISABLED_ALPHA else 1f),
                )
            }
            if (date != null) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = LocalContentColor.current.copy(alpha = if (read) DISABLED_ALPHA else SECONDARY_ALPHA),
                )
            }
        }
    }
}

/** Filter / Sort / Display sheet, the same one the comics chapter list uses. */
@Composable
private fun ChapterSettingsDialog(
    state: NovelState,
    onDismissRequest: () -> Unit,
    onChange: ((NovelState) -> NovelState) -> Unit,
) {
    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOf(
            stringResource(MR.strings.action_filter),
            stringResource(MR.strings.action_sort),
            stringResource(MR.strings.action_display),
        ),
    ) { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> {
                    TriStateItem(
                        label = stringResource(MR.strings.action_filter_unread),
                        state = TriState.entries[state.unreadFilter.coerceIn(0, 2)],
                        onClick = { next -> onChange { it.copy(unreadFilter = next.ordinal) } },
                    )
                    TriStateItem(
                        label = stringResource(MR.strings.action_filter_bookmarked),
                        state = TriState.entries[state.bookmarkedFilter.coerceIn(0, 2)],
                        onClick = { next -> onChange { it.copy(bookmarkedFilter = next.ordinal) } },
                    )
                }
                1 -> {
                    listOf(
                        MR.strings.sort_by_source to NovelChapterSort.SOURCE,
                        MR.strings.sort_by_number to NovelChapterSort.NUMBER,
                        MR.strings.sort_by_upload_date to NovelChapterSort.UPLOAD_DATE,
                        MR.strings.action_sort_alpha to NovelChapterSort.ALPHABET,
                    ).forEach { (label, mode) ->
                        SortItem(
                            label = stringResource(label),
                            sortDescending = state.descending.takeIf { state.sorting == mode },
                            onClick = {
                                onChange {
                                    if (it.sorting == mode) {
                                        it.copy(descending = !it.descending)
                                    } else {
                                        it.copy(sorting = mode, descending = false)
                                    }
                                }
                            },
                        )
                    }
                }
                else -> {
                    listOf(
                        MR.strings.show_title to 0,
                        MR.strings.show_chapter_number to 1,
                    ).forEach { (label, mode) ->
                        RadioItem(
                            label = stringResource(label),
                            selected = state.displayMode == mode,
                            onClick = { onChange { it.copy(displayMode = mode) } },
                        )
                    }
                }
            }
        }
    }
}

// endregion
