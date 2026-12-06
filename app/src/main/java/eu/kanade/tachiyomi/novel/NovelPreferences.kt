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

    /** JSON list of [LibraryEntry]. */
    val library by lazy { store.getString("novel_library", "[]") }

    /** JSON list of [NovelSiteConfig] added by the user. */
    val customSites by lazy { store.getString("novel_custom_sites", "[]") }
}
