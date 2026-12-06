package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GTranslate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.BaseBrowseItem
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.settings.screen.SettingsTranslationScreen
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelLibrarySort
import eu.kanade.tachiyomi.novel.NovelPreferences
import eu.kanade.tachiyomi.novel.NovelRepository
import eu.kanade.tachiyomi.novel.NovelState
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import tachiyomi.presentation.core.util.collectAsState

/** Main screen of the novel mode, laid out like the comics app: Library / History / Browse / More. */
class NovelHomeScreen : Screen() {

    @Composable
    override fun Content() {
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var libraryQuery by rememberSaveable { mutableStateOf<String?>(null) }
        var showLibrarySettings by remember { mutableStateOf(false) }

        val unreadFilter by NovelPreferences.libraryUnreadFilter.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                when (tab) {
                    0 -> SearchToolbar(
                        titleContent = { AppBarTitle(stringResource(MR.strings.label_library)) },
                        searchQuery = libraryQuery,
                        onChangeSearchQuery = { libraryQuery = it },
                        actions = {
                            AppBarActions(
                                listOf(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_filter),
                                        icon = Icons.Outlined.FilterList,
                                        iconTint = if (unreadFilter != 0) MaterialTheme.colorScheme.active else null,
                                        onClick = { showLibrarySettings = true },
                                    ),
                                ),
                            )
                        },
                        scrollBehavior = scrollBehavior,
                    )
                    1 -> AppBar(
                        title = stringResource(MR.strings.label_recent_manga),
                        scrollBehavior = scrollBehavior,
                    )
                    2 -> AppBar(
                        title = stringResource(MR.strings.browse),
                        scrollBehavior = scrollBehavior,
                    )
                    else -> AppBar(
                        title = stringResource(MR.strings.label_more),
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null) },
                        label = { Text(stringResource(MR.strings.label_library)) },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Outlined.History, contentDescription = null) },
                        label = { Text(stringResource(MR.strings.label_recent_manga)) },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Outlined.Explore, contentDescription = null) },
                        label = { Text(stringResource(MR.strings.browse)) },
                    )
                    NavigationBarItem(
                        selected = tab == 3,
                        onClick = { tab = 3 },
                        icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
                        label = { Text(stringResource(MR.strings.label_more)) },
                    )
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> LibraryTab(query = libraryQuery)
                    1 -> HistoryTab()
                    2 -> SourcesTab()
                    else -> MoreTab()
                }
            }
        }

        if (showLibrarySettings) {
            LibrarySettingsDialog(onDismissRequest = { showLibrarySettings = false })
        }
    }
}

// region library

@Composable
private fun LibraryTab(query: String?) {
    val navigator = LocalNavigator.currentOrThrow
    val states by NovelRepository.statesFlow().collectAsState(initial = NovelRepository.states())
    val unreadFilter by NovelPreferences.libraryUnreadFilter.collectAsState()
    val sort by NovelPreferences.librarySort.collectAsState()
    val descending by NovelPreferences.librarySortDescending.collectAsState()
    var removeTarget by remember { mutableStateOf<NovelState?>(null) }

    val entries = remember(states, query, unreadFilter, sort, descending) {
        val filtered = states
            .filter { it.inLibrary }
            .filter { query.isNullOrBlank() || it.title.contains(query, ignoreCase = true) }
            .filter {
                when (unreadFilter) {
                    1 -> it.unreadCount > 0
                    2 -> it.chapterCount > 0 && it.unreadCount == 0
                    else -> true
                }
            }
        val comparator: Comparator<NovelState> = when (sort) {
            NovelLibrarySort.LAST_READ -> compareBy { it.lastReadAt }
            NovelLibrarySort.DATE_ADDED -> compareBy { it.addedAt }
            NovelLibrarySort.UNREAD_COUNT -> compareBy { it.unreadCount }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        val sorted = filtered.sortedWith(comparator)
        if (descending) sorted.reversed() else sorted
    }

    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(MR.strings.information_empty_library),
                modifier = Modifier.padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(128.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(entries, key = { it.url }) { e ->
                val lastChapter = e.lastChapterUrl
                NovelCompactGridItem(
                    title = e.title,
                    cover = e.cover,
                    onClick = { navigator.push(NovelDetailsScreen(e.siteId, e.url, e.title, e.cover)) },
                    onLongClick = { removeTarget = e },
                    badgesStart = { if (e.unreadCount > 0) Badge(text = "${e.unreadCount}") },
                    onClickContinueReading = if (lastChapter != null) {
                        { navigator.push(NovelChapterScreen(e.siteId, e.url, lastChapter)) }
                    } else {
                        null
                    },
                )
            }
        }
    }

    val target = removeTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(target.title) },
            text = { Text(stringResource(SYMR.strings.novel_remove_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        NovelRepository.toggleLibrary(NovelItem(target.siteId, target.url, target.title, target.cover))
                        removeTarget = null
                    },
                ) { Text(stringResource(MR.strings.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

@Composable
private fun LibrarySettingsDialog(onDismissRequest: () -> Unit) {
    val unreadFilter by NovelPreferences.libraryUnreadFilter.collectAsState()
    val sort by NovelPreferences.librarySort.collectAsState()
    val descending by NovelPreferences.librarySortDescending.collectAsState()

    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = listOf(
            stringResource(MR.strings.action_filter),
            stringResource(MR.strings.action_sort),
        ),
    ) { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> TriStateItem(
                    label = stringResource(MR.strings.action_filter_unread),
                    state = TriState.entries[unreadFilter.coerceIn(0, 2)],
                    onClick = { NovelPreferences.libraryUnreadFilter.set(it.ordinal) },
                )
                else -> listOf(
                    MR.strings.action_sort_alpha to NovelLibrarySort.ALPHABETICAL,
                    MR.strings.action_sort_last_read to NovelLibrarySort.LAST_READ,
                    MR.strings.action_sort_date_added to NovelLibrarySort.DATE_ADDED,
                    MR.strings.action_sort_unread_count to NovelLibrarySort.UNREAD_COUNT,
                ).forEach { (label, mode) ->
                    SortItem(
                        label = stringResource(label),
                        sortDescending = descending.takeIf { sort == mode },
                        onClick = {
                            if (sort == mode) {
                                NovelPreferences.librarySortDescending.set(!descending)
                            } else {
                                NovelPreferences.librarySort.set(mode)
                                NovelPreferences.librarySortDescending.set(false)
                            }
                        },
                    )
                }
            }
        }
    }
}

// endregion

// region history

@Composable
private fun HistoryTab() {
    val navigator = LocalNavigator.currentOrThrow
    val states by NovelRepository.statesFlow().collectAsState(initial = NovelRepository.states())
    val history = remember(states) {
        states.filter { it.lastReadAt > 0L && it.lastChapterUrl != null }.sortedByDescending { it.lastReadAt }
    }

    if (history.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(MR.strings.information_no_recent_manga),
                modifier = Modifier.padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(history, key = { it.url }) { e ->
            val chapterUrl = e.lastChapterUrl ?: return@items
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickableRow { navigator.push(NovelChapterScreen(e.siteId, e.url, chapterUrl)) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MangaCover.Book(
                    modifier = Modifier.width(56.dp),
                    data = e.cover,
                )
                Column(
                    modifier = Modifier.weight(1f).padding(start = 16.dp),
                ) {
                    Text(
                        text = e.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${e.lastChapterName.orEmpty()} • ${relativeDateText(e.lastReadAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { NovelRepository.clearHistory(NovelItem(e.siteId, e.url, e.title, e.cover)) },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(MR.strings.action_remove),
                    )
                }
            }
        }
    }
}

// endregion

// region sources

@Composable
private fun SourcesTab() {
    val navigator = LocalNavigator.currentOrThrow
    val sites = remember { NovelRepository.sites() }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sites, key = { it.id }) { site ->
            BaseBrowseItem(
                onClickItem = { navigator.push(NovelBrowseScreen(site.id, startLatest = false)) },
                icon = {
                    Box(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = site.name.take(1).uppercase(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                },
                content = {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = site.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(
                            text = site.baseUrl.removePrefix("https://").removePrefix("http://"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                action = {
                    if (site.latestUrl.isNotBlank()) {
                        TextButton(onClick = { navigator.push(NovelBrowseScreen(site.id, startLatest = true)) }) {
                            Text(
                                text = stringResource(MR.strings.latest),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
            )
        }
    }
}

// endregion

// region more

@Composable
private fun MoreTab() {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var definition by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val custom = remember(refresh) { NovelRepository.customSites() }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            TextPreferenceWidget(
                title = stringResource(SYMR.strings.comic_mode_switch),
                icon = Icons.Outlined.SwapHoriz,
                onPreferenceClick = { NovelPreferences.novelMode.set(false) },
            )
        }
        item {
            TextPreferenceWidget(
                title = stringResource(SYMR.strings.novel_settings_translation),
                subtitle = stringResource(SYMR.strings.novel_settings_translation_summary),
                icon = Icons.Outlined.GTranslate,
                onPreferenceClick = { navigator.push(SettingsTranslationScreen) },
            )
        }
        item {
            TextPreferenceWidget(
                title = stringResource(SYMR.strings.novel_settings_add_site),
                subtitle = stringResource(SYMR.strings.novel_settings_add_site_summary),
                icon = Icons.Outlined.AddCircleOutline,
                onPreferenceClick = { showAdd = true },
            )
        }
        items(custom, key = { "custom_${it.id}" }) { site ->
            TextPreferenceWidget(
                title = site.name,
                subtitle = site.baseUrl,
                icon = Icons.Outlined.Delete,
                onPreferenceClick = {
                    NovelRepository.removeSite(site.id)
                    refresh++
                },
            )
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(SYMR.strings.novel_settings_add_site)) },
            text = {
                OutlinedTextField(
                    value = definition,
                    onValueChange = { definition = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    maxLines = 12,
                    placeholder = { Text("{ \"id\": \"mysite\", \"name\": \"My site\", ... }") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (NovelRepository.addSite(definition)) {
                            context.toast(SYMR.strings.novel_site_added)
                            definition = ""
                            showAdd = false
                            refresh++
                        } else {
                            context.toast(SYMR.strings.novel_site_invalid)
                        }
                    },
                ) { Text(stringResource(MR.strings.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

// endregion
