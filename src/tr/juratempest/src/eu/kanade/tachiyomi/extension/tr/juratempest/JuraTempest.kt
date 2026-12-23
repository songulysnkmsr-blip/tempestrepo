package eu.kanade.tachiyomi.extension.tr.juratempest

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class JuraTempest : HttpSource() {

    // Kaynak ID'sinin (6705015340834810281) korunması ve mevcut kütüphanenin bozulmaması için isim sabit tutulur.
    override val name = "Jura Tempest"

    override val baseUrl = "https://mangatempest.com"

    private val apiBaseUrl = "$baseUrl/api/v1"

    override val lang = "tr"

    override val supportsLatest = true

    private val pageCursors = ConcurrentHashMap<String, String>()

    override val client: OkHttpClient = network.cloudflareClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override fun headersBuilder(): Headers.Builder = Headers.Builder()
        .add(
            "User-Agent",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1",
        )
        .add("Origin", baseUrl)
        .add("Referer", "$baseUrl/")
        .add("Accept", "application/json, text/plain, */*")

    // ---------- Listing (Popular / Latest / Search) ----------

    override fun popularMangaRequest(page: Int): Request =
        buildMangaListRequest(page = page, sort = "popular", query = "", cursorScope = "popular")

    override fun popularMangaParse(response: Response): MangasPage =
        parseMangaList(response)

    override fun latestUpdatesRequest(page: Int): Request =
        buildMangaListRequest(page = page, sort = "latest", query = "", cursorScope = "latest")

    override fun latestUpdatesParse(response: Response): MangasPage =
        parseMangaList(response)

    override fun searchMangaRequest(page: Int, query: String, filters: FilterList): Request {
        val cleanQuery = normalizeSearchQuery(query)
        val sort = if (cleanQuery.isEmpty()) "popular" else null
        val scope = "search:${cleanQuery.lowercase(Locale.ROOT)}"
        return buildMangaListRequest(page = page, sort = sort, query = cleanQuery, cursorScope = scope)
    }

    override fun searchMangaParse(response: Response): MangasPage =
        parseMangaList(response)

    private fun buildMangaListRequest(
        page: Int,
        sort: String?,
        query: String,
        cursorScope: String,
    ): Request {
        if (page <= 1) {
            val iter = pageCursors.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().startsWith("$cursorScope|")) {
                    iter.remove()
                }
            }
        }

        val urlBuilder = "$apiBaseUrl/manga".toHttpUrl().newBuilder()
            .addQueryParameter("limit", LIST_PAGE_SIZE.toString())

        if (!sort.isNullOrBlank()) {
            urlBuilder.addQueryParameter("sort", sort)
        }
        if (query.isNotBlank()) {
            urlBuilder.addQueryParameter("q", query)
        }

        if (page > 1) {
            val cursor = pageCursors["$cursorScope|$page"]
            if (cursor.isNullOrBlank()) {
                urlBuilder.fragment("missing|$cursorScope|$page")
                return GET(urlBuilder.build().toString(), headers)
            }
            urlBuilder.addQueryParameter("cursor", cursor)
        }

        urlBuilder.fragment("ok|$cursorScope|$page")
        return GET(urlBuilder.build().toString(), headers)
    }

    private fun parseMangaList(response: Response): MangasPage {
        val fragment = response.request.url.fragment.orEmpty()
        if (fragment.startsWith("missing|")) {
            return MangasPage(emptyList(), false)
        }

        val body = response.body?.string().orEmpty().trim()
        if (body.isEmpty() || !body.startsWith("{")) {
            return MangasPage(emptyList(), false)
        }

        val json = JSONObject(body)
        val items = json.optJSONArray("items") ?: JSONArray()
        val mangas = mutableListOf<SManga>()

        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val slug = obj.optString("slug").trim()
            if (slug.isBlank()) continue

            val manga = SManga.create().apply {
                url = "/manga/$slug"
                title = obj.optString("title").trim()
                thumbnail_url = resolveUrl(obj.optString("coverUrl"))
            }
            mangas.add(manga)
        }

        val nextCursor = if (json.isNull("nextCursor")) "" else json.optString("nextCursor").trim()
        val hasNextPage = nextCursor.isNotBlank() && mangas.isNotEmpty()

        if (hasNextPage && fragment.startsWith("ok|")) {
            val lastPipe = fragment.lastIndexOf('|')
            if (lastPipe > 3) {
                val scope = fragment.substring(3, lastPipe)
                val currentPage = fragment.substring(lastPipe + 1).toIntOrNull() ?: 1
                pageCursors["$scope|${currentPage + 1}"] = nextCursor
            }
        }

        return MangasPage(mangas, hasNextPage)
    }

    // ---------- Manga Details ----------

    override fun getMangaUrl(manga: SManga): String = "$baseUrl/manga/${slugOf(manga.url)}"

    override fun mangaDetailsRequest(manga: SManga): Request =
        GET("$apiBaseUrl/manga/${slugOf(manga.url)}", headers)

    override fun mangaDetailsParse(response: Response): SManga {
        val obj = JSONObject(response.body?.string().orEmpty())
        return SManga.create().apply {
            val slug = obj.optString("slug").trim()
            if (slug.isNotBlank()) {
                url = "/manga/$slug"
            }
            title = obj.optString("title").trim()
            thumbnail_url = resolveUrl(obj.optString("coverUrl"))

            val desc = if (obj.isNull("description")) "" else obj.optString("description").trim()
            val altList = mutableListOf<String>()
            val altArr = obj.optJSONArray("altTitles")
            if (altArr != null) {
                for (i in 0 until altArr.length()) {
                    val alt = altArr.optString(i).trim()
                    if (alt.isNotBlank() && alt != "null") {
                        altList.add(alt)
                    }
                }
            }
            description = buildString {
                if (desc.isNotBlank()) append(desc)
                if (altList.isNotEmpty()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Alternatif İsimler: ")
                    append(altList.joinToString(", "))
                }
            }.takeIf { it.isNotBlank() }

            author = obj.optString("author").trim().takeIf { it.isNotBlank() && it != "null" }
            artist = obj.optString("artist").trim().takeIf { it.isNotBlank() && it != "null" } ?: author

            val genresList = mutableListOf<String>()
            val genresArr = obj.optJSONArray("genres")
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val item = genresArr.opt(i)
                    val g = when (item) {
                        is JSONObject -> item.optString("name").ifBlank { item.optString("slug") }
                        is String -> item
                        else -> ""
                    }.trim()
                    if (g.isNotBlank() && g != "null") {
                        genresList.add(g)
                    }
                }
            }

            val kind = if (obj.isNull("kind")) "" else obj.optString("kind").trim()
            if (kind.isNotBlank()) {
                genresList.add(kind.lowercase().replaceFirstChar { it.uppercase() })
            }

            val demographic = if (obj.isNull("demographic")) "" else obj.optString("demographic").trim()
            if (demographic.isNotBlank()) {
                genresList.add(demographic.lowercase().replaceFirstChar { it.uppercase() })
            }

            genre = genresList.distinct().joinToString(", ").takeIf { it.isNotBlank() }

            status = when (obj.optString("status").trim().lowercase(Locale.ROOT)) {
                "ongoing" -> SManga.ONGOING
                "completed" -> SManga.COMPLETED
                "hiatus" -> SManga.ON_HIATUS
                "cancelled", "dropped" -> SManga.CANCELLED
                else -> SManga.UNKNOWN
            }
            initialized = true
        }
    }

    // ---------- Chapters ----------

    override fun chapterListRequest(manga: SManga): Request =
        GET("$apiBaseUrl/manga/${slugOf(manga.url)}/chapters", headers)

    override fun chapterListParse(response: Response): List<SChapter> {
        val segments = response.request.url.pathSegments
        val mangaIdx = segments.indexOf("manga")
        val mangaSlug = if (mangaIdx >= 0 && mangaIdx + 1 < segments.size) segments[mangaIdx + 1] else ""

        val arr = JSONArray(response.body?.string().orEmpty())
        val chapters = mutableListOf<SChapter>()
        val offsetDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT)
        val utcDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        for (i in 0 until arr.length()) {
            val ch = arr.optJSONObject(i) ?: continue
            val chapterId = ch.optLong("id", -1L)
            if (chapterId <= 0L || mangaSlug.isBlank()) continue

            val numObj = ch.optDouble("number", 0.0)
            val numStr = formatNumber(numObj)
            val rawTitle = if (ch.isNull("title")) "" else ch.optString("title").trim()

            val chapter = SChapter.create().apply {
                // /<mangaSlug>/<chapterNumber>/<chapterId>
                url = "/$mangaSlug/$numStr/$chapterId"
                name = when {
                    rawTitle.isBlank() -> "Bölüm $numStr"
                    rawTitle.startsWith("Bölüm", ignoreCase = true) -> rawTitle
                    else -> "Bölüm $numStr - $rawTitle"
                }
                chapter_number = numObj.toFloat()
                date_upload = parseIsoDate(ch.optString("publishedAt"), offsetDateFormat, utcDateFormat)
            }
            chapters.add(chapter)
        }

        return chapters.sortedByDescending { it.chapter_number }
    }

    override fun getChapterUrl(chapter: SChapter): String {
        val parts = chapter.url.trim('/').split('/').filter { it.isNotBlank() }
        return when {
            parts.size >= 3 && parts[0] == "read" -> "$baseUrl/read/${parts[1]}/${parts[2]}"
            parts.size >= 2 -> {
                val series = parts[0]
                val rawNum = parts[1]
                val cleanNum = extractChapterNumberStr(rawNum)
                "$baseUrl/read/$series/$cleanNum"
            }
            else -> baseUrl
        }
    }

    // ---------- Pages ----------

    override fun pageListRequest(chapter: SChapter): Request {
        val parts = chapter.url.trim('/').split('/').filter { it.isNotBlank() }
        val lastPart = parts.lastOrNull().orEmpty()

        if (parts.size >= 3 && lastPart.isNotEmpty() && lastPart.all { it.isDigit() }) {
            return GET("$apiBaseUrl/chapters/$lastPart", headers)
        }

        // Eski juratempe.st kayıtlı bölümler için geri uyumluluk (<mangaSlug>/<bolum-X>)
        val series = parts.firstOrNull().orEmpty()
        val legacyNum = extractChapterNumberStr(lastPart)
        return GET("$apiBaseUrl/manga/$series/chapters#legacyNum=$legacyNum", headers)
    }

    override fun pageListParse(response: Response): List<Page> {
        val rawBody = response.body?.string().orEmpty().trim()
        if (rawBody.isEmpty()) return emptyList()

        val json = if (rawBody.startsWith("[")) {
            val legacyNum = response.request.url.fragment
                ?.substringAfter("legacyNum=", "")
                .orEmpty()
            val arr = JSONArray(rawBody)
            var matchedId = -1L
            for (i in 0 until arr.length()) {
                val ch = arr.optJSONObject(i) ?: continue
                if (formatNumber(ch.optDouble("number", -1.0)) == legacyNum) {
                    matchedId = ch.optLong("id", -1L)
                    break
                }
            }
            if (matchedId <= 0L) return emptyList()
            client.newCall(GET("$apiBaseUrl/chapters/$matchedId", headers)).execute().use { detailRes ->
                val detailBody = detailRes.body?.string().orEmpty().trim()
                if (!detailRes.isSuccessful || !detailBody.startsWith("{")) return emptyList()
                JSONObject(detailBody)
            }
        } else {
            JSONObject(rawBody)
        }

        val mangaSlug = json.optString("mangaSlug").trim()
        val numStr = formatNumber(json.optDouble("number", 0.0))
        val encrypted = json.optBoolean("encrypted", false)
        val pagesArr = json.optJSONArray("pages") ?: JSONArray()

        if (!encrypted) {
            val pages = mutableListOf<Page>()
            for (i in 0 until pagesArr.length()) {
                val pageObj = pagesArr.optJSONObject(i) ?: continue
                val segments = pageObj.optJSONArray("segments")
                if (segments != null && segments.length() > 0) {
                    for (j in 0 until segments.length()) {
                        val segObj = segments.optJSONObject(j) ?: continue
                        val segUrl = resolveUrl(segObj.optString("url")) ?: continue
                        pages.add(Page(pages.size, "", segUrl))
                    }
                } else {
                    val pageUrl = resolveUrl(pageObj.optString("url")) ?: continue
                    pages.add(Page(pages.size, "", pageUrl))
                }
            }
            if (pages.isNotEmpty()) return pages
        }

        if (encrypted) {
            val webViewUrl = if (mangaSlug.isNotBlank()) {
                "$baseUrl/read/$mangaSlug/$numStr"
            } else {
                baseUrl
            }
            throw Exception(
                "Bu bölüm site tarafından şifrelenmiştir (Cloudflare Turnstile + DRM). Sağ üstteki WebView (Dünya) simgesine dokunarak doğrudan okuyabilirsiniz: $webViewUrl",
            )
        }

        return emptyList()
    }

    override fun imageUrlParse(response: Response): String {
        throw UnsupportedOperationException("Not used.")
    }

    // ---------- Helpers ----------

    private fun resolveUrl(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty() || clean == "null") return null
        return when {
            clean.startsWith("http://") || clean.startsWith("https://") -> clean
            clean.startsWith("/") -> "$baseUrl$clean"
            else -> "$baseUrl/$clean"
        }
    }

    private fun slugOf(url: String): String =
        url.trim().trim('/').substringBefore('?').substringBefore('#').substringAfterLast('/')

    private fun normalizeSearchQuery(query: String): String {
        val trimmed = query.trim()
        if (trimmed.contains("/manga/")) {
            return trimmed.substringAfter("/manga/").trim('/').substringBefore('/').replace('-', ' ')
        }
        return trimmed
    }

    private fun formatNumber(num: Double): String =
        if (num % 1.0 == 0.0) num.toLong().toString() else num.toString()

    private fun extractChapterNumberStr(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.toDoubleOrNull() != null) return trimmed
        return Regex("([0-9]+(?:\\.[0-9]+)?)").find(trimmed)?.groupValues?.get(1) ?: trimmed
    }

    private fun parseIsoDate(
        raw: String,
        offsetFormat: SimpleDateFormat,
        utcFormat: SimpleDateFormat,
    ): Long {
        val clean = raw.trim()
        if (clean.isEmpty() || clean == "null") return 0L
        val normalized = clean.replace(FRACTIONAL_SECONDS_REGEX, "")
        try {
            val parsed = offsetFormat.parse(normalized)
            if (parsed != null) return parsed.time
        } catch (_: Exception) {
        }
        return try {
            val timestamp = if (normalized.length >= 19) normalized.substring(0, 19) else normalized
            utcFormat.parse(timestamp)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}

private const val LIST_PAGE_SIZE = 50
private val FRACTIONAL_SECONDS_REGEX = Regex("\\.\\d+")
