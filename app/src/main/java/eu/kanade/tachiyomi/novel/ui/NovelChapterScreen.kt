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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GTranslate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelItem
import eu.kanade.tachiyomi.novel.NovelPreferences
import eu.kanade.tachiyomi.novel.NovelRepository
import eu.kanade.tachiyomi.ui.reader.translation.ReaderTranslator
import eu.kanade.tachiyomi.ui.reader.translation.TranslationPreferences
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import tachiyomi.i18n.MR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Chapter reader with on-demand translation (same Google Translate settings as page translation). */
class NovelChapterScreen(
    private val siteId: String,
    private val novelUrl: String,
    private val startChapterUrl: String,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val translationPrefs = remember { Injekt.get<TranslationPreferences>() }

        var currentUrl by rememberSaveable { mutableStateOf(startChapterUrl) }
        // chapters in reading order (first chapter first)
        var chapters by remember { mutableStateOf(NovelRepository.chapterLists[novelUrl].orEmpty()) }
        val index = chapters.indexOfFirst { it.url == currentUrl }
        val states by NovelRepository.statesFlow().collectAsState(initial = NovelRepository.states())
        val novelState = states.firstOrNull { it.url == novelUrl }
        val novel = NovelItem(siteId, novelUrl, novelState?.title.orEmpty(), novelState?.cover)
        val listState = rememberLazyListState()
        var paragraphs by remember { mutableStateOf<List<String>>(emptyList()) }
        var translated by remember { mutableStateOf<List<String?>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var failed by remember { mutableStateOf(false) }
        var translating by remember { mutableStateOf(false) }
        var retry by remember { mutableIntStateOf(0) }
        var showStyle by remember { mutableStateOf(false) }

        val translateOn by NovelPreferences.translateOn.collectAsState()
        val fontSize by NovelPreferences.fontSize.collectAsState()
        val theme by NovelPreferences.theme.collectAsState()
        val target by translationPrefs.targetLanguage.collectAsState()

        // chapter list (needed when the app was restarted and the list is gone from memory)
        LaunchedEffect(novelUrl) {
            if (chapters.isEmpty()) {
                try {
                    val list = NovelRepository.cachedMeta(novelUrl)?.chapters
                        ?: NovelRepository.scraper(siteId).load(novelUrl).second
                    NovelRepository.chapterLists[novelUrl] = list
                    chapters = list
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed = true
                    loading = false
                }
            }
        }

        // load the text of the current chapter
        LaunchedEffect(currentUrl, chapters, retry) {
            val chapter = chapters.getOrNull(index) ?: return@LaunchedEffect
            loading = true
            failed = false
            paragraphs = emptyList()
            translated = emptyList()
            try {
                paragraphs = NovelRepository.chapterText(siteId, chapter.url)
                NovelRepository.setLastRead(novel, chapter)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }

        // translate it when translation is on
        LaunchedEffect(currentUrl, paragraphs, translateOn) {
            val chapter = chapters.getOrNull(index)
            if (!translateOn || paragraphs.isEmpty() || chapter == null) {
                translated = emptyList()
                return@LaunchedEffect
            }
            val signature = translationPrefs.signature()
            NovelRepository.cachedTranslation(chapter.url, signature)
                ?.takeIf { it.size == paragraphs.size }
                ?.let {
                    translated = it
                    return@LaunchedEffect
                }
            translating = true
            try {
                val out = arrayOfNulls<String>(paragraphs.size)
                for (group in groupParagraphs(paragraphs, GROUP_CHARS)) {
                    translateGroup(paragraphs, group, out)
                    translated = out.toList()
                }
                if (out.all { it != null }) {
                    NovelRepository.saveTranslation(chapter.url, signature, out.map { it ?: "" })
                } else if (out.all { it == null }) {
                    context.toast(SYMR.strings.novel_translation_failed)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.toast(SYMR.strings.novel_translation_failed)
            } finally {
                translating = false
            }
        }

        // the chapter counts as read when its end was reached
        val atEnd by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()
                last != null && last.index == info.totalItemsCount - 1
            }
        }
        LaunchedEffect(atEnd, currentUrl, paragraphs) {
            if (atEnd && paragraphs.isNotEmpty()) NovelRepository.setRead(novel, listOf(currentUrl), true)
        }

        val bookmarked = novelState?.bookmarkedUrls?.contains(currentUrl) == true

        val (bg, fg) = when (theme) {
            1 -> Color(0xFFF4ECD8) to Color(0xFF3B3226)
            2 -> Color(0xFF121212) to Color(0xFFD8D8D8)
            else -> Color(0xFFFFFFFF) to Color(0xFF1B1B1B)
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = chapters.getOrNull(index)?.name.orEmpty(),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        AppBarActions(
                            listOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.action_filter_bookmarked),
                                    icon = if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    onClick = { NovelRepository.setBookmarked(novel, listOf(currentUrl), !bookmarked) },
                                ),
                                AppBar.Action(
                                    title = stringResource(SYMR.strings.novel_translate),
                                    icon = Icons.Outlined.GTranslate,
                                    iconTint = if (translateOn) MaterialTheme.colorScheme.primary else null,
                                    onClick = { NovelPreferences.translateOn.set(!translateOn) },
                                ),
                                AppBar.Action(
                                    title = stringResource(SYMR.strings.novel_reader_appearance),
                                    icon = Icons.Outlined.TextFields,
                                    onClick = { showStyle = true },
                                ),
                            ),
                        )
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).background(bg)) {
                if (loading) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else if (failed) {
                    Column(Modifier.align(Alignment.Center).padding(32.dp)) {
                        Text(stringResource(SYMR.strings.novel_load_failed), color = fg)
                        TextButton(onClick = { retry++ }) { Text("Retry") }
                    }
                } else {
                    LaunchedEffect(currentUrl) { listState.scrollToItem(0) }
                    val rtl = translateOn && translated.isNotEmpty() && target in TranslationPreferences.RTL_LANGUAGES
                    val direction = if (rtl) LayoutDirection.Rtl else LocalLayoutDirection.current

                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy((fontSize * 0.7f).dp),
                        ) {
                            if (translating) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(Modifier.padding(end = 12.dp), strokeWidth = 2.dp)
                                        Text(stringResource(SYMR.strings.novel_translating), color = fg)
                                    }
                                }
                            }
                            itemsIndexed(paragraphs) { i, original ->
                                Text(
                                    text = translated.getOrNull(i)?.takeIf { it.isNotBlank() } ?: original,
                                    color = fg,
                                    fontSize = fontSize.sp,
                                    lineHeight = (fontSize * 1.6f).sp,
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        enabled = index > 0,
                                        onClick = { currentUrl = chapters[index - 1].url },
                                    ) { Text("‹") }
                                    Text("${index + 1} / ${chapters.size}", color = fg)
                                    Button(
                                        enabled = index in 0 until chapters.size - 1,
                                        onClick = { currentUrl = chapters[index + 1].url },
                                    ) { Text("›") }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showStyle) {
            AlertDialog(
                onDismissRequest = { showStyle = false },
                confirmButton = { TextButton(onClick = { showStyle = false }) { Text("OK") } },
                title = { Text(stringResource(SYMR.strings.novel_reader_appearance)) },
                text = {
                    Column {
                        Text("$fontSize sp")
                        Slider(
                            value = fontSize.toFloat(),
                            onValueChange = { NovelPreferences.fontSize.set(it.toInt()) },
                            valueRange = 12f..32f,
                            steps = 19,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                SYMR.strings.novel_theme_light,
                                SYMR.strings.novel_theme_sepia,
                                SYMR.strings.novel_theme_dark,
                            ).forEachIndexed { i, res ->
                                FilterChip(
                                    selected = theme == i,
                                    onClick = { NovelPreferences.theme.set(i) },
                                    label = { Text(stringResource(res)) },
                                )
                            }
                        }
                    }
                },
            )
        }
    }

    /** Groups neighbouring paragraphs so a chapter needs a handful of requests instead of one per paragraph. */
    private fun groupParagraphs(list: List<String>, maxChars: Int): List<List<Int>> {
        val groups = ArrayList<List<Int>>()
        var current = ArrayList<Int>()
        var size = 0
        list.forEachIndexed { i, p ->
            if (current.isNotEmpty() && size + p.length + 1 > maxChars) {
                groups.add(current)
                current = ArrayList()
                size = 0
            }
            current.add(i)
            size += p.length + 1
        }
        if (current.isNotEmpty()) groups.add(current)
        return groups
    }

    private suspend fun translateGroup(paragraphs: List<String>, group: List<Int>, out: Array<String?>) {
        val translator = ReaderTranslator.instance
        if (group.size == 1) {
            out[group[0]] = translator.translateTexts(listOf(paragraphs[group[0]])).firstOrNull()
            return
        }
        val joined = group.joinToString("\n") { paragraphs[it] }
        val lines = translator.translateTexts(listOf(joined), keepLines = true).firstOrNull()
            ?.split('\n')?.filter { it.isNotBlank() }
        if (lines != null && lines.size == group.size) {
            group.forEachIndexed { i, idx -> out[idx] = lines[i] }
        } else {
            // line breaks did not survive: translate this group paragraph by paragraph
            val each = translator.translateTexts(group.map { paragraphs[it] })
            group.forEachIndexed { i, idx -> out[idx] = each.getOrNull(i) }
        }
    }

    private companion object {
        const val GROUP_CHARS = 1200
    }
}
