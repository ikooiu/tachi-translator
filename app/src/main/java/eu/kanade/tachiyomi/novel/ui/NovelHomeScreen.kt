package eu.kanade.tachiyomi.novel.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GTranslate
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.SettingsTranslationScreen
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.novel.NovelPreferences
import eu.kanade.tachiyomi.novel.NovelRepository
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

/** Main screen of the novel mode: Library / Browse / Settings. */
class NovelHomeScreen : Screen() {

    @Composable
    override fun Content() {
        var tab by rememberSaveable { mutableIntStateOf(0) }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(SYMR.strings.novel_mode_title),
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null) },
                        label = { Text(stringResource(SYMR.strings.novel_tab_library)) },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Outlined.Explore, contentDescription = null) },
                        label = { Text(stringResource(SYMR.strings.novel_tab_browse)) },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text(stringResource(SYMR.strings.novel_tab_settings)) },
                    )
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (tab) {
                    0 -> LibraryTab()
                    1 -> BrowseTab()
                    else -> SettingsTab()
                }
            }
        }
    }
}

@Composable
private fun LibraryTab() {
    val navigator = LocalNavigator.currentOrThrow
    val entries by NovelRepository.libraryFlow().collectAsState(initial = NovelRepository.library())

    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(SYMR.strings.novel_library_empty),
                modifier = Modifier.padding(32.dp),
            )
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(entries.sortedByDescending { it.addedAt }, key = { it.url }) { e ->
            val site = NovelRepository.site(e.siteId)?.name.orEmpty()
            val read = e.readUrls.size
            NovelRow(
                title = e.title,
                cover = e.cover,
                subtitle = if (read > 0) "$site • $read ✓" else site,
                onClick = { navigator.push(NovelDetailsScreen(e.siteId, e.url, e.title, e.cover)) },
            )
        }
    }
}

@Composable
private fun BrowseTab() {
    val navigator = LocalNavigator.currentOrThrow
    val sites = remember { NovelRepository.sites() }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sites, key = { it.id }) { site ->
            TextPreferenceWidget(
                title = site.name,
                subtitle = site.baseUrl,
                icon = Icons.Outlined.Language,
                onPreferenceClick = { navigator.push(NovelBrowseScreen(site.id)) },
            )
        }
    }
}

@Composable
private fun SettingsTab() {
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
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel") }
            },
        )
    }
}
