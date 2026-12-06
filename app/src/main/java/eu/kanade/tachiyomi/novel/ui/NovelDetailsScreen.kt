package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelChapterRef
import eu.kanade.tachiyomi.novel.NovelDetails
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelRepository
import kotlinx.coroutines.CancellationException
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

/** Novel page: info, add to library, chapter list. */
class NovelDetailsScreen(
    private val siteId: String,
    private val url: String,
    private val title: String,
    private val cover: String?,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        var details by remember { mutableStateOf<NovelDetails?>(null) }
        var chapters by remember { mutableStateOf(NovelRepository.chapterLists[url].orEmpty()) }
        var loading by remember { mutableStateOf(chapters.isEmpty()) }
        var failed by remember { mutableStateOf(false) }
        var retry by remember { mutableIntStateOf(0) }
        var expanded by remember { mutableStateOf(false) }

        val library by NovelRepository.libraryFlow().collectAsState(initial = NovelRepository.library())
        val entry = library.firstOrNull { it.url == url }

        LaunchedEffect(url, retry) {
            loading = true
            failed = false
            try {
                val (d, list) = NovelRepository.scraper(siteId).load(url)
                details = d
                chapters = list
                NovelRepository.chapterLists[url] = list
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = details?.title?.takeIf { it.isNotBlank() } ?: title,
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        NovelRow(
                            title = details?.title?.takeIf { it.isNotBlank() } ?: title,
                            cover = details?.cover ?: cover,
                            subtitle = details?.author?.takeIf { it.isNotBlank() },
                            onClick = {},
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val item = NovelItem(siteId, url, details?.title?.takeIf { it.isNotBlank() } ?: title, details?.cover ?: cover)
                            if (entry == null) {
                                Button(onClick = { NovelRepository.add(item) }) {
                                    Text(stringResource(SYMR.strings.novel_add_to_library))
                                }
                            } else {
                                OutlinedButton(onClick = { NovelRepository.remove(url) }) {
                                    Text(stringResource(SYMR.strings.novel_remove_from_library))
                                }
                            }
                            val last = entry?.lastChapterUrl
                            val lastIndex = chapters.indexOfFirst { it.url == last }
                            if (lastIndex >= 0) {
                                Button(onClick = { navigator.push(NovelChapterScreen(siteId, url, lastIndex)) }) {
                                    Text(stringResource(SYMR.strings.novel_continue))
                                }
                            }
                        }
                    }
                    val description = details?.description.orEmpty()
                    if (description.isNotBlank()) {
                        item {
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = if (expanded) Int.MAX_VALUE else 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expanded = !expanded }
                                    .padding(16.dp),
                            )
                        }
                    }
                    item {
                        Text(
                            text = "${stringResource(SYMR.strings.novel_chapters)} (${chapters.size})",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    itemsIndexed(chapters, key = { _, c: NovelChapterRef -> c.url }) { index, c ->
                        val read = entry?.readUrls?.contains(c.url) == true
                        Text(
                            text = c.name,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (read) 0.5f else 1f)
                                .clickable { navigator.push(NovelChapterScreen(siteId, url, index)) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                if (loading && chapters.isEmpty()) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
                if (failed && chapters.isEmpty()) {
                    Column(Modifier.align(Alignment.Center).padding(32.dp)) {
                        Text(stringResource(SYMR.strings.novel_load_failed))
                        TextButton(onClick = { retry++ }) { Text("Retry") }
                    }
                }
            }
        }
    }
}
