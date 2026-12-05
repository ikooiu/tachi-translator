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

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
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
            searchUrl = "https://www.royalroad.com/fictions/search?title={query}&page={page}",
            listItem = ".fiction-list-item",
            listLink = "h2.fiction-title a",
            listTitle = "h2.fiction-title a",
            detailTitle = "h1",
            detailCover = "img.thumbnail",
            detailAuthor = "h4 a[href*=profile]",
            detailDescription = ".description",
            chapterItem = "#chapters tbody tr a[href*=chapter]",
            contentSelector = ".chapter-content",
        ),
        NovelSiteConfig(
            id = "novelfull",
            name = "NovelFull",
            baseUrl = "https://novelfull.com",
            popularUrl = "https://novelfull.com/most-popular?page={page}",
            searchUrl = "https://novelfull.com/search?keyword={query}&page={page}",
            listItem = ".list-truyen .row",
            listLink = "h3.truyen-title a",
            listTitle = "h3.truyen-title a",
            detailTitle = "h3.title",
            detailCover = ".book img",
            detailAuthor = ".info a[href*=author]",
            detailDescription = ".desc-text",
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

    // region library

    private fun decodeLibrary(raw: String): List<LibraryEntry> = try {
        json.decodeFromString(ListSerializer(LibraryEntry.serializer()), raw)
    } catch (_: Exception) {
        emptyList()
    }

    fun library(): List<LibraryEntry> = decodeLibrary(NovelPreferences.library.get())

    fun libraryFlow(): Flow<List<LibraryEntry>> = NovelPreferences.library.changes().map { decodeLibrary(it) }

    private fun saveLibrary(list: List<LibraryEntry>) {
        NovelPreferences.library.set(json.encodeToString(ListSerializer(LibraryEntry.serializer()), list))
    }

    fun entry(url: String): LibraryEntry? = library().firstOrNull { it.url == url }

    fun add(item: NovelItem) {
        if (entry(item.url) != null) return
        saveLibrary(library() + LibraryEntry(item.siteId, item.url, item.title, item.cover, addedAt = System.currentTimeMillis()))
    }

    fun remove(url: String) = saveLibrary(library().filterNot { it.url == url })

    /** Remembers the chapter in the library (only for novels that are in it). */
    fun markRead(novelUrl: String, chapterUrl: String) {
        val list = library()
        if (list.none { it.url == novelUrl }) return
        saveLibrary(
            list.map {
                if (it.url == novelUrl) it.copy(readUrls = it.readUrls + chapterUrl, lastChapterUrl = chapterUrl) else it
            },
        )
    }

    // endregion

    // region chapter text + translation

    private fun key(vararg parts: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        parts.forEach { md.update(it.toByteArray()); md.update(0.toByte()) }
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
