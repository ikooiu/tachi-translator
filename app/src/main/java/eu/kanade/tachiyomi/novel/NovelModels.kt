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
    /** Some sites load the chapter list from an ajax url that needs the novel id found on the page. */
    val idSelector: String = "",
    val idAttr: String = "",
    /** Empty = the chapter links are on the novel page itself. */
    val chapterListUrl: String = "",
    val chapterItem: String,
    val chapterHrefAttr: String = "href",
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

data class NovelDetails(
    val author: String,
    val description: String,
    val cover: String?,
    val title: String,
)

@Serializable
data class NovelChapterRef(
    val name: String,
    val url: String,
)

@Serializable
data class LibraryEntry(
    val siteId: String,
    val url: String,
    val title: String,
    val cover: String? = null,
    val readUrls: Set<String> = emptySet(),
    val lastChapterUrl: String? = null,
    val addedAt: Long = 0L,
)
