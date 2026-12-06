package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

/** Popular list and search of one novel site, with endless scrolling. */
class NovelBrowseScreen(private val siteId: String) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val site = remember { NovelRepository.site(siteId) }

        var query by rememberSaveable { mutableStateOf("") }
        var activeQuery by rememberSaveable { mutableStateOf("") }
        val results = remember { mutableStateListOf<NovelItem>() }
        var page by remember { mutableStateOf(1) }
        var loading by remember { mutableStateOf(false) }
        var endReached by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()

        fun loadNext() {
            if (loading || endReached) return
            loading = true
            failed = false
            val q = activeQuery
            val p = page
            scope.launch {
                try {
                    val scraper = NovelRepository.scraper(siteId)
                    val result = if (q.isBlank()) scraper.popular(p) else scraper.search(q, p)
                    if (q != activeQuery) return@launch
                    val fresh = result.filter { r -> results.none { it.url == r.url } }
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

        // new search -> start over
        LaunchedEffect(activeQuery) {
            results.clear()
            page = 1
            endReached = false
            loading = false
            loadNext()
        }
        // endless scrolling
        LaunchedEffect(listState) {
            snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { last ->
                    if (results.isNotEmpty() && last >= results.size - 3) loadNext()
                }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = site?.name.orEmpty(),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    placeholder = { Text(stringResource(SYMR.strings.novel_search)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { activeQuery = query.trim() }),
                )
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(results, key = { it.url }) { item ->
                            NovelRow(
                                title = item.title,
                                cover = item.cover,
                                onClick = {
                                    navigator.push(NovelDetailsScreen(item.siteId, item.url, item.title, item.cover))
                                },
                            )
                        }
                        if (loading && results.isNotEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                    }
                    if (loading && results.isEmpty()) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    }
                    if (failed) {
                        Column(Modifier.align(Alignment.Center).padding(32.dp)) {
                            Text(stringResource(SYMR.strings.novel_load_failed))
                            TextButton(onClick = { loadNext() }) { Text("Retry") }
                        }
                    }
                }
            }
        }
    }
}
