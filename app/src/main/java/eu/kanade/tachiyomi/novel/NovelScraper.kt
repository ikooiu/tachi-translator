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

    suspend fun search(query: String, page: Int): List<NovelItem> {
        val url = cfg.searchUrl
            .replace("{query}", URLEncoder.encode(query, "UTF-8"))
            .replace("{page}", page.toString())
        return parseList(fetch(url))
    }

    private fun parseList(doc: Document): List<NovelItem> {
        return doc.select(cfg.listItem).mapNotNull { el ->
            val link = el.selectFirst(cfg.listLink)?.absUrl("href")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = el.selectFirst(cfg.listTitle)?.text()?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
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
        )
        val chapterDoc = if (cfg.chapterListUrl.isBlank()) {
            doc
        } else {
            val id = if (cfg.idSelector.isBlank()) "" else doc.selectFirst(cfg.idSelector)?.attr(cfg.idAttr).orEmpty()
            fetch(cfg.chapterListUrl.replace("{id}", id).replace("{url}", url))
        }
        var chapters = chapterDoc.select(cfg.chapterItem).mapNotNull { el ->
            val href = if (cfg.chapterHrefAttr == "href") {
                el.absUrl("href")
            } else {
                absolute(chapterDoc.location().ifBlank { url }, el.attr(cfg.chapterHrefAttr))
            }
            if (href.isBlank()) return@mapNotNull null
            NovelChapterRef(el.text().trim().ifBlank { href.substringAfterLast('/') }, href)
        }.distinctBy { it.url }
        if (cfg.chapterReverse) chapters = chapters.reversed()
        return details to chapters
    }

    /** Paragraphs of one chapter. */
    suspend fun chapter(url: String): List<String> {
        val doc = fetch(url)
        if (cfg.removeSelectors.isNotBlank()) doc.select(cfg.removeSelectors).remove()
        val el = doc.selectFirst(cfg.contentSelector) ?: error("Chapter text not found (selector: ${cfg.contentSelector})")
        val paragraphs = el.select("p").map { it.text().trim() }.filter { it.isNotBlank() }
        if (paragraphs.isNotEmpty()) return paragraphs
        return el.wholeText().split('\n').map { it.trim() }.filter { it.isNotBlank() }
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
