package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

/** One source: Popular / Latest listing and search, as an endless grid like the comics source screen. */
class NovelBrowseScreen(
    private val siteId: String,
    private val startLatest: Boolean,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val site = remember { NovelRepository.site(siteId) }
        val scraper = remember { NovelRepository.scraper(siteId) }
        val states by NovelRepository.statesFlow().collectAsState(initial = NovelRepository.states())
        val inLibrary = remember(states) { states.filter { it.inLibrary }.map { it.url }.toSet() }

        // 0 = popular, 1 = latest, 2 = search results
        var mode by rememberSaveable { mutableIntStateOf(if (startLatest) 1 else 0) }
        var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
        var activeQuery by rememberSaveable { mutableStateOf("") }

        val results = remember { mutableStateListOf<NovelItem>() }
        var page by remember { mutableIntStateOf(1) }
        var loading by remember { mutableStateOf(false) }
        var endReached by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        val gridState = rememberLazyGridState()

        fun loadNext() {
            if (loading || endReached) return
            loading = true
            failed = false
            val currentMode = mode
            val query = activeQuery
            val p = page
            scope.launch {
                try {
                    val list = when (currentMode) {
                        2 -> scraper.search(query, p)
                        1 -> scraper.latest(p)
                        else -> scraper.popular(p)
                    }
                    // the listing changed while this page was loading
                    if (currentMode != mode || query != activeQuery) return@launch
                    val fresh = list.filter { r -> results.none { it.url == r.url } }
                    if (fresh.isEmpty()) endReached = true
                    results.addAll(fresh)
                    page = p + 1
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                } finally {
                    loading = false
                }
            }
        }

        // listing changed -> start again
        LaunchedEffect(mode, activeQuery) {
            results.clear()
            page = 1
            endReached = false
            loading = false
            loadNext()
        }
        // endless scrolling
        LaunchedEffect(gridState) {
            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { last ->
                    if (results.isNotEmpty() && last >= results.size - 4) loadNext()
                }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                SearchToolbar(
                    titleContent = { AppBarTitle(site?.name.orEmpty()) },
                    searchQuery = searchQuery,
                    onChangeSearchQuery = { searchQuery = it },
                    onSearch = {
                        val q = it.trim()
                        if (q.isNotEmpty()) {
                            activeQuery = q
                            mode = 2
                        }
                    },
                    onClickCloseSearch = {
                        searchQuery = null
                        if (mode == 2) {
                            activeQuery = ""
                            mode = 0
                        }
                    },
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                // Popular / Latest chips, like the comics source screen
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = mode == 0,
                        onClick = {
                            searchQuery = null
                            activeQuery = ""
                            mode = 0
                        },
                        label = { Text(stringResource(MR.strings.popular)) },
                        leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null) },
                    )
                    if (scraper.supportsLatest) {
                        FilterChip(
                            selected = mode == 1,
                            onClick = {
                                searchQuery = null
                                activeQuery = ""
                                mode = 1
                            },
                            label = { Text(stringResource(MR.strings.latest)) },
                            leadingIcon = { Icon(Icons.Outlined.NewReleases, contentDescription = null) },
                        )
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(128.dp),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(results, key = { it.url }) { novel ->
                            val saved = novel.url in inLibrary
                            NovelCompactGridItem(
                                title = novel.title,
                                cover = novel.cover,
                                coverAlpha = if (saved) IN_LIBRARY_COVER_ALPHA else 1f,
                                badgesStart = {
                                    if (saved) Badge(imageVector = Icons.Outlined.CollectionsBookmark)
                                },
                                onClick = {
                                    navigator.push(
                                        NovelDetailsScreen(novel.siteId, novel.url, novel.title, novel.cover),
                                    )
                                },
                                // long press adds / removes from the library, like the comics app
                                onLongClick = { NovelRepository.toggleLibrary(novel) },
                            )
                        }
                        if (loading && results.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }
                    if (loading && results.isEmpty()) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    }
                    if (!loading && results.isEmpty() && !failed && endReached) {
                        Text(
                            text = stringResource(MR.strings.no_results_found),
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                        )
                    }
                    if (failed) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stringResource(SYMR.strings.novel_load_failed))
                            TextButton(onClick = { loadNext() }) { Text(stringResource(MR.strings.action_retry)) }
                        }
                    }
                }
            }
        }
    }
}
