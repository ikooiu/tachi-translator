package eu.kanade.tachiyomi.novel

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.net.URI
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime

/** Generic selector-driven scraper for one novel website. */
class NovelScraper(
    private val cfg: NovelSiteConfig,
    private val network: NetworkHelper = Injekt.get(),
) {

    private suspend fun fetch(url: String): Document {
        val html = network.cloudflareClient.newCall(GET(url, cache = CacheControl.FORCE_NETWORK))
            .awaitSuccess()
            .use { withContext(Dispatchers.IO) { it.body.string() } }
        return Jsoup.parse(html, url)
    }

    suspend fun popular(page: Int): List<NovelItem> {
        return parseList(fetch(cfg.popularUrl.replace("{page}", page.toString())))
    }

    val supportsLatest: Boolean get() = cfg.latestUrl.isNotBlank()

    suspend fun latest(page: Int): List<NovelItem> {
        return parseList(fetch(cfg.latestUrl.replace("{page}", page.toString())))
    }

    suspend fun search(query: String, page: Int): List<NovelItem> {
        val url = cfg.searchUrl
            .replace("{query}", URLEncoder.encode(query, "UTF-8"))
            .replace("{page}", page.toString())
        return parseList(fetch(url))
    }

    private fun parseList(doc: Document): List<NovelItem> {
        return doc.select(cfg.listItem).mapNotNull { el ->
            val link = el.selectFirst(cfg.listLink)?.absUrl("href")?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val title = el.selectFirst(cfg.listTitle)?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            NovelItem(cfg.id, link, title, el.selectFirst(cfg.listCover)?.let { cover(it, cfg.coverAttr) })
        }.distinctBy { it.url }
    }

    private fun cover(img: Element, attr: String): String? {
        for (a in listOf(attr, "data-src", "data-lazy-src", "src")) {
            val v = img.absUrl(a)
            if (v.isNotBlank()) return v
        }
        return null
    }

    /** Novel page: details and the full chapter list (oldest first). */
    suspend fun load(url: String): Pair<NovelDetails, List<NovelChapterRef>> {
        val doc = fetch(url)
        val details = NovelDetails(
            title = text(doc, cfg.detailTitle),
            cover = if (cfg.detailCover.isBlank()) null else doc.selectFirst(cfg.detailCover)?.let { cover(it, "src") },
            author = text(doc, cfg.detailAuthor),
            description = text(doc, cfg.detailDescription),
            status = parseStatus(text(doc, cfg.detailStatus)),
            genres = if (cfg.detailGenres.isBlank()) {
                emptyList()
            } else {
                doc.select(cfg.detailGenres).map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
            },
        )
        val chapterDoc = if (cfg.chapterListUrl.isBlank()) {
            doc
        } else {
            val id = if (cfg.idSelector.isBlank()) "" else doc.selectFirst(cfg.idSelector)?.attr(cfg.idAttr).orEmpty()
            fetch(cfg.chapterListUrl.replace("{id}", id).replace("{url}", url))
        }
        val rowSelector = cfg.chapterRow.ifBlank { cfg.chapterItem }
        var chapters = chapterDoc.select(rowSelector).mapNotNull { row ->
            val el = if (cfg.chapterRow.isBlank()) row else row.selectFirst(cfg.chapterItem) ?: return@mapNotNull null
            val href = if (cfg.chapterHrefAttr == "href") {
                el.absUrl("href")
            } else {
                absolute(chapterDoc.location().ifBlank { url }, el.attr(cfg.chapterHrefAttr))
            }
            if (href.isBlank()) return@mapNotNull null
            val name = el.text().trim().ifBlank { href.substringAfterLast('/') }
            val date = if (cfg.chapterRow.isNotBlank() && cfg.chapterDate.isNotBlank()) {
                row.selectFirst(cfg.chapterDate)?.let { d ->
                    parseDate(d.attr(cfg.chapterDateAttr).ifBlank { d.text() })
                } ?: 0L
            } else {
                0L
            }
            NovelChapterRef(name, href, chapterNumber(name), date)
        }.distinctBy { it.url }
        if (cfg.chapterReverse) chapters = chapters.reversed()
        return details to chapters
    }

    /** Paragraphs of one chapter. */
    suspend fun chapter(url: String): List<String> {
        val doc = fetch(url)
        if (cfg.removeSelectors.isNotBlank()) doc.select(cfg.removeSelectors).remove()
        val el = doc.selectFirst(cfg.contentSelector)
            ?: error("Chapter text not found (selector: ${cfg.contentSelector})")
        val paragraphs = el.select("p").map { it.text().trim() }.filter { it.isNotBlank() }
        if (paragraphs.isNotEmpty()) return paragraphs
        return el.wholeText().split('\n').map { it.trim() }.filter { it.isNotBlank() }
    }

    private fun chapterNumber(name: String): Float {
        return Regex("(\\d+(?:\\.\\d+)?)").find(name)?.value?.toFloatOrNull() ?: -1f
    }

    private fun parseDate(value: String): Long {
        val v = value.trim()
        if (v.isBlank()) return 0L
        return try {
            OffsetDateTime.parse(v).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                Instant.parse(v).toEpochMilli()
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun parseStatus(text: String): Int {
        val t = text.lowercase()
        return when {
            t.isBlank() -> 0
            "ongoing" in t || "on-going" in t || "on going" in t -> 1
            "complete" in t || "finished" in t -> 2
            "hiatus" in t -> 6
            "cancel" in t || "drop" in t -> 5
            else -> 0
        }
    }

    private fun text(doc: Document, selector: String): String {
        if (selector.isBlank()) return ""
        return doc.selectFirst(selector)?.text()?.trim().orEmpty()
    }

    private fun absolute(base: String, value: String): String {
        if (value.isBlank()) return ""
        return try {
            URI(base).resolve(value.trim()).toString()
        } catch (_: Exception) {
            value
        }
    }
}
