package eu.kanade.tachiyomi.novel

import kotlinx.serialization.Serializable

/**
 * Describes a novel website with CSS selectors, so a site can be added without writing code.
 * URL templates accept {page}, {query} (url-encoded) and, for [chapterListUrl], {id} and {url}.
 */
@Serializable
data class NovelSiteConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    // browse
    val popularUrl: String,
    /** Optional: enables the "Latest" button. */
    val latestUrl: String = "",
    val searchUrl: String,
    val listItem: String,
    val listLink: String = "a",
    val listTitle: String = "a",
    val listCover: String = "img",
    val coverAttr: String = "src",
    // novel page
    val detailTitle: String = "h1",
    val detailCover: String = "",
    val detailAuthor: String = "",
    val detailDescription: String = "",
    /** Text of this element is mapped to ongoing / completed / hiatus / cancelled. */
    val detailStatus: String = "",
    /** Every match is one genre tag. */
    val detailGenres: String = "",
    /** Some sites load the chapter list from an ajax url that needs the novel id found on the page. */
    val idSelector: String = "",
    val idAttr: String = "",
    /** Empty = the chapter links are on the novel page itself. */
    val chapterListUrl: String = "",
    /** Optional row that contains both the chapter link and its date. */
    val chapterRow: String = "",
    val chapterItem: String,
    val chapterHrefAttr: String = "href",
    /** Optional: selector (inside the row) of the element holding the upload date. */
    val chapterDate: String = "",
    val chapterDateAttr: String = "datetime",
    val chapterReverse: Boolean = false,
    // chapter page
    val contentSelector: String,
    val removeSelectors: String = "script,style,iframe,.adsbygoogle,.ads",
)

@Serializable
data class NovelItem(
    val siteId: String,
    val url: String,
    val title: String,
    val cover: String? = null,
)

@Serializable
data class NovelDetails(
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val cover: String? = null,
    /** Same values as SManga: 0 unknown, 1 ongoing, 2 completed, 5 cancelled, 6 on hiatus. */
    val status: Int = 0,
    val genres: List<String> = emptyList(),
)

@Serializable
data class NovelChapterRef(
    val name: String,
    val url: String,
    /** Number found in the name, -1 when there is none. */
    val number: Float = -1f,
    /** Upload date in epoch millis, 0 when unknown. */
    val dateUpload: Long = 0L,
)

/** Novel page data kept on the device so the page opens instantly and offline. */
@Serializable
data class NovelMeta(
    val details: NovelDetails,
    /** Source order: the first chapter of the novel first. */
    val chapters: List<NovelChapterRef>,
)

object NovelChapterSort {
    const val SOURCE = 0
    const val NUMBER = 1
    const val UPLOAD_DATE = 2
    const val ALPHABET = 3
}

/**
 * Everything the app remembers about one novel: library membership, read chapters, bookmarks, last read
 * chapter (history) and the chapter list settings (filter / sort / display), like the comics app does per manga.
 */
@Serializable
data class NovelState(
    val siteId: String,
    val url: String,
    val title: String,
    val cover: String? = null,
    val inLibrary: Boolean = false,
    val addedAt: Long = 0L,
    val readUrls: Set<String> = emptySet(),
    val bookmarkedUrls: Set<String> = emptySet(),
    val lastChapterUrl: String? = null,
    val lastChapterName: String? = null,
    val lastReadAt: Long = 0L,
    val chapterCount: Int = 0,
    // chapter list settings
    val sorting: Int = NovelChapterSort.SOURCE,
    /** true = newest chapter first (default of the comics app too). */
    val descending: Boolean = true,
    /** 0 off, 1 show only, 2 hide: same as TriState ordinal. */
    val unreadFilter: Int = 0,
    val bookmarkedFilter: Int = 0,
    /** 0 = chapter title, 1 = "Chapter <number>". */
    val displayMode: Int = 0,
) {
    val unreadCount: Int get() = (chapterCount - readUrls.size).coerceAtLeast(0)
}
