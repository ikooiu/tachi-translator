package eu.kanade.tachiyomi.novel

import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Settings of the novel mode. Not part of the DI graph: read through this object. */
object NovelPreferences {

    private val store: PreferenceStore by lazy { Injekt.get() }

    /** true = the whole app shows the novel mode, false = the normal comics app. */
    val novelMode by lazy { store.getBoolean("novel_mode", false) }

    val fontSize by lazy { store.getInt("novel_font_size", 18) }

    /** 0 light, 1 sepia, 2 dark. */
    val theme by lazy { store.getInt("novel_theme", 0) }

    /** Translate chapters automatically when opened. */
    val translateOn by lazy { store.getBoolean("novel_translate_on", false) }

    /** JSON list of [NovelState]: library, read marks, bookmarks, history and chapter settings. */
    val states by lazy { store.getString("novel_states", "[]") }

    /** JSON list of [NovelSiteConfig] added by the user. */
    val customSites by lazy { store.getString("novel_custom_sites", "[]") }

    val librarySort by lazy { store.getInt("novel_library_sort", NovelLibrarySort.ALPHABETICAL) }
    val librarySortDescending by lazy { store.getBoolean("novel_library_sort_desc", false) }

    /** 0 = off, 1 = only novels with unread chapters, 2 = only fully read. */
    val libraryUnreadFilter by lazy { store.getInt("novel_library_unread_filter", 0) }
}

object NovelLibrarySort {
    const val ALPHABETICAL = 0
    const val LAST_READ = 1
    const val DATE_ADDED = 2
    const val UNREAD_COUNT = 3
}
