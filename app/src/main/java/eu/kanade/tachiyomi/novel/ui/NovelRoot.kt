package eu.kanade.tachiyomi.novel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.DefaultNavigatorScreenTransition
import eu.kanade.presentation.util.LocalBackPress

/** Root of the novel mode. Shown by MainActivity instead of the comics app while novel mode is on. */
@Composable
fun NovelRoot() {
    Navigator(screen = NovelHomeScreen()) { navigator ->
        BackHandler(enabled = navigator.canPop) { navigator.pop() }
        CompositionLocalProvider(LocalBackPress provides { navigator.pop() }) {
            DefaultNavigatorScreenTransition(navigator = navigator)
        }
    }
}
