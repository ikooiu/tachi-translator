package eu.kanade.tachiyomi.novel

import android.app.Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.security.MessageDigest

/** Sites, library, and the caches for chapter text and translations of the novel mode. */
object NovelRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val context: Application by lazy { Injekt.get() }
    private val textDir by lazy { File(context.cacheDir, "novel_text") }
    private val translatedDir by lazy { File(context.cacheDir, "novel_translated") }

    /** Chapter lists of the novels opened in this session, so the reader can go to the next chapter. */
    val chapterLists = HashMap<String, List<NovelChapterRef>>()

    // region sites

    val defaultSites: List<NovelSiteConfig> = listOf(
        NovelSiteConfig(
            id = "royalroad",
            name = "Royal Road",
            baseUrl = "https://www.royalroad.com",
            popularUrl = "https://www.royalroad.com/fictions/weekly-popular?page={page}",
            latestUrl = "https://www.royalroad.com/fictions/latest-updates?page={page}",
            searchUrl = "https://www.royalroad.com/fictions/search?title={query}&page={page}",
            listItem = ".fiction-list-item",
            listLink = "h2.fiction-title a",
            listTitle = "h2.fiction-title a",
            detailTitle = "h1",
            detailCover = "img.thumbnail",
            detailAuthor = "h4 a[href*=profile]",
            detailDescription = ".description",
            detailGenres = ".fiction-info .tags a",
            chapterRow = "#chapters tbody tr",
            chapterItem = "a[href*=chapter]",
            chapterDate = "time",
            contentSelector = ".chapter-content",
        ),
        NovelSiteConfig(
            id = "novelfull",
            name = "NovelFull",
            baseUrl = "https://novelfull.com",
            popularUrl = "https://novelfull.com/most-popular?page={page}",
            latestUrl = "https://novelfull.com/latest-release-novel?page={page}",
            searchUrl = "https://novelfull.com/search?keyword={query}&page={page}",
            listItem = ".list-truyen .row",
            listLink = "h3.truyen-title a",
            listTitle = "h3.truyen-title a",
            detailTitle = "h3.title",
            detailCover = ".book img",
            detailAuthor = ".info a[href*=author]",
            detailDescription = ".desc-text",
            detailStatus = ".info a[href*=status]",
            detailGenres = ".info a[href*=genre]",
            idSelector = "#rating",
            idAttr = "data-novel-id",
            chapterListUrl = "https://novelfull.com/ajax/chapter-option?novelId={id}",
            chapterItem = "option",
            chapterHrefAttr = "value",
            contentSelector = "#chapter-content, #chr-content",
        ),
    )

    fun customSites(): List<NovelSiteConfig> = try {
        json.decodeFromString(ListSerializer(NovelSiteConfig.serializer()), NovelPreferences.customSites.get())
    } catch (_: Exception) {
        emptyList()
    }

    fun sites(): List<NovelSiteConfig> = defaultSites + customSites()

    fun site(id: String): NovelSiteConfig? = sites().firstOrNull { it.id == id }

    fun scraper(siteId: String): NovelScraper = NovelScraper(site(siteId) ?: error("Unknown site $siteId"))

    /** Adds (or replaces) a site from its JSON definition. Returns false if the JSON is not valid. */
    fun addSite(definition: String): Boolean {
        return try {
            val cfg = json.decodeFromString(NovelSiteConfig.serializer(), definition.trim())
            if (cfg.id.isBlank() || cfg.baseUrl.isBlank()) return false
            val list = customSites().filterNot { it.id == cfg.id } + cfg
            NovelPreferences.customSites.set(json.encodeToString(ListSerializer(NovelSiteConfig.serializer()), list))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun removeSite(id: String) {
        val list = customSites().filterNot { it.id == id }
        NovelPreferences.customSites.set(json.encodeToString(ListSerializer(NovelSiteConfig.serializer()), list))
    }

    // endregion

    // region states (library, read marks, bookmarks, history, chapter settings)

    private val statesSerializer = ListSerializer(NovelState.serializer())

    private fun decodeStates(raw: String): List<NovelState> = try {
        json.decodeFromString(statesSerializer, raw)
    } catch (_: Exception) {
        emptyList()
    }

    fun states(): List<NovelState> = decodeStates(NovelPreferences.states.get())

    fun statesFlow(): Flow<List<NovelState>> = NovelPreferences.states.changes().map { decodeStates(it) }

    fun state(url: String): NovelState? = states().firstOrNull { it.url == url }

    /** Changes the state of a novel (creates it if the novel was never seen before). */
    fun edit(item: NovelItem, block: (NovelState) -> NovelState) {
        val list = states().toMutableList()
        val i = list.indexOfFirst { it.url == item.url }
        val current = if (i >= 0) list[i] else NovelState(item.siteId, item.url, item.title, item.cover)
        val updated = block(current)
        if (i >= 0) list[i] = updated else list.add(updated)
        NovelPreferences.states.set(json.encodeToString(statesSerializer, list))
    }

    fun toggleLibrary(item: NovelItem) = edit(item) {
        if (it.inLibrary) {
            it.copy(inLibrary = false)
        } else {
            it.copy(
                inLibrary = true,
                addedAt = System.currentTimeMillis(),
                title = item.title,
                cover = item.cover ?: it.cover,
            )
        }
    }

    fun setRead(item: NovelItem, chapterUrls: Collection<String>, read: Boolean) = edit(item) {
        it.copy(readUrls = if (read) it.readUrls + chapterUrls else it.readUrls - chapterUrls.toSet())
    }

    fun setBookmarked(item: NovelItem, chapterUrls: Collection<String>, bookmarked: Boolean) = edit(item) {
        it.copy(
            bookmarkedUrls = if (bookmarked) {
                it.bookmarkedUrls + chapterUrls
            } else {
                it.bookmarkedUrls - chapterUrls.toSet()
            },
        )
    }

    /** Remembers the chapter being read (this is what the History tab shows). */
    fun setLastRead(item: NovelItem, chapter: NovelChapterRef) = edit(item) {
        it.copy(lastChapterUrl = chapter.url, lastChapterName = chapter.name, lastReadAt = System.currentTimeMillis())
    }

    fun clearHistory(item: NovelItem) = edit(item) { it.copy(lastReadAt = 0L) }

    fun setChapterCount(item: NovelItem, count: Int) = edit(item) { it.copy(chapterCount = count) }

    // endregion

    // region page cache

    private val metaDir by lazy { File(context.cacheDir, "novel_meta") }

    suspend fun cachedMeta(url: String): NovelMeta? = withContext(Dispatchers.IO) {
        try {
            val file = File(metaDir, key(url))
            if (file.isFile) json.decodeFromString(NovelMeta.serializer(), file.readText()) else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveMeta(url: String, meta: NovelMeta) = withContext(Dispatchers.IO) {
        try {
            metaDir.mkdirs()
            File(metaDir, key(url)).writeText(json.encodeToString(NovelMeta.serializer(), meta))
        } catch (_: Exception) {
        }
    }

    // endregion

    // region chapter text + translation

    private fun key(vararg parts: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        parts.forEach {
            md.update(it.toByteArray())
            md.update(0.toByte())
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun chapterText(siteId: String, url: String): List<String> = withContext(Dispatchers.IO) {
        val file = File(textDir, key(url))
        readList(file)?.let { return@withContext it }
        val paragraphs = scraper(siteId).chapter(url)
        writeList(file, paragraphs)
        paragraphs
    }

    private fun translatedFile(url: String, signature: String) = File(translatedDir, key(url, signature))

    suspend fun cachedTranslation(url: String, signature: String): List<String>? =
        withContext(Dispatchers.IO) { readList(translatedFile(url, signature)) }

    suspend fun saveTranslation(url: String, signature: String, paragraphs: List<String>) =
        withContext(Dispatchers.IO) { writeList(translatedFile(url, signature), paragraphs) }

    fun clearCaches() {
        textDir.deleteRecursively()
        metaDir.deleteRecursively()
        translatedDir.deleteRecursively()
    }

    private fun readList(file: File): List<String>? = try {
        if (file.isFile) json.decodeFromString(ListSerializer(String.serializer()), file.readText()) else null
    } catch (_: Exception) {
        null
    }

    private fun writeList(file: File, list: List<String>) {
        try {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(ListSerializer(String.serializer()), list))
        } catch (_: Exception) {
        }
    }

    // endregion
}
