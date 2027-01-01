package com.indo

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject
import org.jsoup.nodes.Element
import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class LK21 : MainAPI() {
    override var mainUrl = "https://tv1.nontondrama.vip"
    override var name = "LK21"
    override val hasMainPage = true
    override var lang = "id"
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.TvSeries, TvType.Movie)

    private val movieUrl = "https://tv1.nontondrama.vip"
    private val seriesUrl = "https://tv1.nontondrama.vip"

    private val defaultHeaders = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
        "Referer" to "$seriesUrl/"
    )

    override val mainPage = mainPageOf(
        "$movieUrl/latest" to "Film Terbaru",
        "$movieUrl/populer" to "Film Populer",
        "$movieUrl/top-movie-today" to "Top Movies / Box Office",
        "$movieUrl/rating" to "Film Rating Tertinggi",
        "$seriesUrl/latest" to "Series Terbaru",
        "$seriesUrl/populer" to "Series Populer",
        "$seriesUrl/series/ongoing" to "Series Ongoing",
        "$seriesUrl/series/complete" to "Series Komplit",
        "$seriesUrl/series/asian" to "Drama Asia",
        "$seriesUrl/series/west" to "West Series"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val url = if (page <= 1) {
            "${request.data}/"
        } else {
            "${request.data}/page/$page"
        }

        val isMovieReq = request.data.contains("d21.team")
        val reqHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
            "Referer" to if (isMovieReq) "$movieUrl/" else "$seriesUrl/"
        )

        val doc = app.get(url, headers = reqHeaders).document
        val items = doc.select("article[itemscope], article").mapNotNull { toSearchResponse(it, isMovieReq) }
        return newHomePageResponse(request.name, items)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val searchUrl = "$seriesUrl/search?s=${query.trim().replace(" ", "+")}"
        val doc = app.get(searchUrl, headers = defaultHeaders).document
        val body = doc.selectFirst("body")
        val apiBase = body?.attr("data-search_url")?.ifBlank { null } ?: "https://gudangvape.com/"
        val thumbBase = body?.attr("data-thumbnail_url")?.ifBlank { null } ?: "https://poster.assetsy.de/wp-content/uploads/"

        val encodedQuery = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val apiUrl = "${apiBase.trimEnd('/')}/search.php?s=$encodedQuery&page=1"

        val apiRes = try {
            app.get(
                apiUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
                    "Referer" to "$seriesUrl/",
                    "Origin" to seriesUrl
                )
            ).text
        } catch (_: Exception) {
            null
        }

        if (!apiRes.isNullOrBlank()) {
            val json = try { JSONObject(apiRes) } catch (_: Exception) { null }
            val data = json?.optJSONArray("data")
            if (data != null && data.length() > 0) {
                val results = mutableListOf<SearchResponse>()
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val slug = item.optString("slug").trim().removePrefix("/")
                    if (slug.isBlank()) continue

                    val typeStr = item.optString("type").lowercase()
                    val isSeries = typeStr == "series"
                    val href = if (isSeries) "$seriesUrl/$slug" else "$movieUrl/$slug"

                    val rawTitle = item.optString("title").ifBlank { slug }
                    val title = rawTitle.replace(Regex("""\(\d{4}\).*$"""), "").trim().ifBlank { rawTitle }
                    val posterPath = item.optString("poster")
                    val posterUrl = if (posterPath.isNotBlank()) {
                        if (posterPath.startsWith("http")) posterPath else "${thumbBase.trimEnd('/')}/$posterPath"
                    } else null
                    val year = item.optInt("year").takeIf { it > 0 }
                    val rating = item.optDouble("rating").takeIf { !it.isNaN() && it > 0.0 }

                    if (isSeries) {
                        results.add(newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                            this.posterUrl = posterUrl
                            this.year = year
                            rating?.let { this.score = Score.from10(it) }
                        })
                    } else {
                        results.add(newMovieSearchResponse(title, href, TvType.Movie) {
                            this.posterUrl = posterUrl
                            this.year = year
                            rating?.let { this.score = Score.from10(it) }
                        })
                    }
                }
                if (results.isNotEmpty()) {
                    return results
                }
            }
        }

        return doc.select("article[itemscope], article").mapNotNull { toSearchResponse(it) }
    }

    private fun toSearchResponse(element: Element, forceMovie: Boolean? = null): SearchResponse? {
        val link = element.selectFirst("figure a[itemprop=url], a[itemprop=url], figure a, a") ?: return null
        val rawHref = link.attr("href").trim()
        if (rawHref.isBlank() || rawHref.startsWith("#")) return null

        val isSeries = when (forceMovie) {
            true -> false
            false -> true
            null -> element.selectFirst("span.episode") != null || rawHref.contains("nontondrama") || (!rawHref.contains("d21.team") && element.selectFirst(".duration:contains(S.)") != null)
        }

        val base = if (isSeries) seriesUrl else movieUrl
        val href = if (rawHref.startsWith("http")) rawHref else "$base/${rawHref.removePrefix("/")}"

        val title = element.selectFirst("h3.poster-title, [itemprop=name], h3")?.text()?.trim()
            ?: link.attr("title")
                .replace(Regex("^(?:Nonton movie|Nonton|Streaming)\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*streaming gratis$", RegexOption.IGNORE_CASE), "")
                .trim()
        if (title.isBlank()) return null

        val poster = element.selectFirst("picture source[srcset]")?.attr("srcset")
            ?: element.selectFirst("img[itemprop=image], img")?.let { img ->
                img.attr("src").ifBlank { img.attr("data-src") }
            }
        val score = element.selectFirst("span[itemprop=ratingValue]")?.text()?.toDoubleOrNull()
        val year = element.selectFirst("span.year, [itemprop=datePublished]")?.text()?.trim()?.toIntOrNull()

        return if (isSeries) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                this.posterUrl = poster
                this.year = year
                score?.let { this.score = Score.from10(it) }
            }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) {
                this.posterUrl = poster
                this.year = year
                score?.let { this.score = Score.from10(it) }
            }
        }
    }

    override suspend fun load(url: String): LoadResponse {
        val isMovieUrl = url.contains("d21.team")
        val reqHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
            "Referer" to if (isMovieUrl) "$movieUrl/" else "$seriesUrl/"
        )

        val doc = app.get(url, headers = reqHeaders).document

        val historyJson = try {
            doc.selectFirst("script#watch-history-data")?.data()?.let { JSONObject(it) }
        } catch (_: Exception) {
            null
        }

        val rawTitle = historyJson?.optString("title")?.ifBlank { null }
            ?: doc.selectFirst("h1.entry-title, h1")?.text()?.trim()
            ?: "LK21"

        val title = rawTitle
            .replace(Regex("^(?:Lk21\\s*|Nonton\\s*)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*Sub Indo.*$", RegexOption.IGNORE_CASE), "")
            .trim()

        val poster = historyJson?.optString("poster")?.ifBlank { null }
            ?: doc.selectFirst("meta[property='og:image']")?.attr("content")
            ?: doc.selectFirst("figure.poster img, picture img, figure img, .poster img")?.let { img ->
                img.attr("src").ifBlank { img.attr("data-src") }
            }

        val plot = doc.selectFirst("div.synopsis, [itemprop=description]")?.text()?.trim()
            ?: doc.selectFirst("meta[property='og:description']")?.attr("content")

        val year = historyJson?.optInt("year")?.takeIf { it > 0 }
            ?: doc.selectFirst("span.year")?.text()?.trim()?.toIntOrNull()
            ?: doc.selectFirst("div.detail p:contains(Release)")?.text()?.let {
                Regex("""(\d{4})""").find(it)?.groupValues?.get(1)?.toIntOrNull()
            }

        val tags = doc.select("main a[href*='/genre/'], .meta-info a[href*='/genre/']").map { it.text().trim() }.distinct()
        val score = historyJson?.optDouble("rating")?.takeIf { !it.isNaN() && it > 0.0 }
            ?: doc.selectFirst("[itemprop=ratingValue]")?.text()?.toDoubleOrNull()

        val seasonDataStr = doc.selectFirst("script#season-data")?.data()
        val episodes = mutableListOf<Episode>()

        if (!seasonDataStr.isNullOrBlank()) {
            try {
                val seasonsJson = JSONObject(seasonDataStr)
                val seasonKeys = seasonsJson.keys().asSequence().toList().sortedBy { it.toIntOrNull() ?: 0 }
                for (sKey in seasonKeys) {
                    val sNum = sKey.toIntOrNull() ?: 1
                    val epArray = seasonsJson.optJSONArray(sKey) ?: continue
                    for (i in 0 until epArray.length()) {
                        val epObj = epArray.optJSONObject(i) ?: continue
                        val epNum = epObj.optInt("episode_no", i + 1)
                        val epSlug = epObj.optString("slug")
                        if (epSlug.isBlank()) continue
                        val epTitle = epObj.optString("title").ifBlank { "S${sNum}E$epNum" }
                        val epUrl = if (epSlug.startsWith("http")) epSlug else "$seriesUrl/$epSlug"
                        episodes.add(newEpisode(epUrl) {
                            this.name = epTitle
                            this.season = sNum
                            this.episode = epNum
                        })
                    }
                }
            } catch (_: Exception) {}
        }

        return if (episodes.isNotEmpty()) {
            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                this.posterUrl = poster
                this.plot = plot
                this.year = year
                this.tags = tags
                score?.let { this.score = Score.from10(it) }
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster
                this.plot = plot
                this.year = year
                this.tags = tags
                score?.let { this.score = Score.from10(it) }
            }
        }
    }


    private fun resolveAbyssUrl(base: String, value: String): String? {
        if (value.isBlank()) return null
        return runCatching {
            val target = URI(value.trim())
            if (target.isAbsolute) target.toString() else URI(base).resolve(target).toString()
        }.getOrNull()
    }

    private fun decodeAbyssMedia(encoded: String): JsonObject? {
        return try {
            val rawBytes = Base64.decode(encoded, Base64.DEFAULT)
            val wrapper = JsonParser.parseString(String(rawBytes, Charsets.ISO_8859_1)).asJsonObject
            val rawMedia = wrapper.get("media") ?: return null
            if (rawMedia.isJsonObject) return rawMedia.asJsonObject
            if (!rawMedia.isJsonPrimitive || !rawMedia.asJsonPrimitive.isString) return null

            val userId = wrapper.get("user_id")?.takeUnless { it.isJsonNull }?.asString ?: return null
            val slug = wrapper.get("slug")?.takeUnless { it.isJsonNull }?.asString ?: return null
            val md5Id = wrapper.get("md5_id")?.takeUnless { it.isJsonNull }?.asString ?: return null
            val seed = "$userId:$slug:$md5Id"
            val firstDot = seed.indexOf('.')
            val cleaned = (if (firstDot == -1) seed else seed.removeRange(firstDot, firstDot + 1))
                .replace(":", "")
                .replace("-", "")
            val keySource = if (cleaned.isNotEmpty() && cleaned.all { it.isDigit() }) {
                ByteArray(seed.length) { index ->
                    val character = seed[index]
                    if (character.isDigit()) character.digitToInt().toByte() else character.code.toByte()
                }
            } else {
                seed.toByteArray(Charsets.UTF_8)
            }
            val key = MessageDigest.getInstance("MD5").digest(keySource)
                .joinToString("") { "%02x".format(it) }
                .toByteArray(Charsets.US_ASCII)
            val encryptedBytes = rawMedia.asString.toByteArray(Charsets.ISO_8859_1)
            val decrypted = Cipher.getInstance("AES/CTR/NoPadding").run {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key.copyOfRange(0, 16)))
                doFinal(encryptedBytes)
            }
            val decoded = JsonParser.parseString(String(decrypted, Charsets.UTF_8))
            if (decoded.isJsonObject) decoded.asJsonObject else null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun extractAbyssSubtitles(enc: String, subtitleCallback: (SubtitleFile) -> Unit) {
        try {
            val rawBytes = android.util.Base64.decode(enc, android.util.Base64.DEFAULT)
            val rawJsonStr = String(rawBytes, Charsets.ISO_8859_1)
            val json = JSONObject(rawJsonStr)
            val md5Id = json.optString("md5_id")
            if (md5Id.isBlank()) return

            val subs = json.optJSONObject("config")?.optJSONArray("subtitles") ?: return
            for (i in 0 until subs.length()) {
                val subObj = subs.optJSONObject(i) ?: continue
                val subSlug = subObj.optString("slug")
                if (subSlug.isBlank()) continue
                val subType = subObj.optString("type", "srt").ifBlank { "srt" }
                val rawLang = subObj.optString("lang", "id").ifBlank { "id" }
                val langLabel = when (rawLang.lowercase()) {
                    "id", "ind", "indonesian", "indonesia" -> "Indonesian"
                    "en", "eng", "english" -> "English"
                    "ms", "may", "malay" -> "Malay"
                    else -> rawLang
                }
                val subUrl = "https://cdn.iamcdn.net/subtitle/$md5Id/$subSlug.$subType"
                subtitleCallback(newSubtitleFile(langLabel, subUrl))
            }
        } catch (_: Exception) {
        }
    }


    private suspend fun extractAbyssPlayer(
        embedUrl: String,
        refererUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        return try {
            val html = app.get(
                embedUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
                    "Referer" to refererUrl
                )
            ).text
            val encoded = Regex("""(?:const|var|let)\s+datas\s*=\s*["']([^"']+)["']""")
                .find(html)?.groupValues?.getOrNull(1)
                ?: return fallbackAbyss(embedUrl, refererUrl, subtitleCallback, callback)

            extractAbyssSubtitles(encoded, subtitleCallback)
            val media = decodeAbyssMedia(encoded)
                ?: return fallbackAbyss(embedUrl, refererUrl, subtitleCallback, callback)
            val hls = media.get("hls")?.takeIf { it.isJsonObject }?.asJsonObject
            val videoUrls = linkedMapOf<String, ExtractorLinkType>()

            fun addVideo(raw: String?, type: ExtractorLinkType) {
                val resolved = raw?.takeIf { it.isNotBlank() }?.let { resolveAbyssUrl(embedUrl, it) } ?: return
                if (resolved.startsWith("https://") || resolved.startsWith("http://")) {
                    videoUrls[resolved] = type
                }
            }

            listOf("file", "url").forEach { key ->
                val raw = hls?.get(key)
                    ?.takeIf { !it.isJsonNull && it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString
                addVideo(raw, ExtractorLinkType.M3U8)
            }
            hls?.get("sources")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { item ->
                val source = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val language = source.get("language")?.takeUnless { it.isJsonNull }?.asString
                if (!language.isNullOrBlank()) return@forEach
                val raw = source.get("file")?.takeUnless { it.isJsonNull }?.asString
                    ?: source.get("url")?.takeUnless { it.isJsonNull }?.asString
                if (raw?.contains(".m3u8", ignoreCase = true) == true) {
                    addVideo(raw, ExtractorLinkType.M3U8)
                }
            }

            val mp4 = media.get("mp4")?.takeIf { it.isJsonObject }?.asJsonObject
            mp4?.get("sources")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { item ->
                val source = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                val rawFile = source.get("file")?.takeUnless { it.isJsonNull }?.asString
                val fileUrl = rawFile?.takeIf { it.isNotBlank() }
                    ?.let { resolveAbyssUrl(embedUrl, it) }
                    ?.let { resolved ->
                        if (resolved.contains("?")) "$resolved&ext=.mp4" else "$resolved?ext=.mp4"
                    }
                val directUrl = if (fileUrl == null) {
                    val base = source.get("url")?.takeUnless { it.isJsonNull }?.asString
                    val path = source.get("path")?.takeUnless { it.isJsonNull }?.asString
                    if (base.isNullOrBlank() || path.isNullOrBlank() || base.contains("sssrr.org")) {
                        null
                    } else {
                        resolveAbyssUrl(embedUrl, base.trimEnd('/') + "/" + path.trimStart('/'))
                    }
                } else null
                addVideo(fileUrl ?: directUrl, ExtractorLinkType.VIDEO)
            }

            if (videoUrls.isEmpty()) {
                return fallbackAbyss(embedUrl, refererUrl, subtitleCallback, callback)
            }
            val origin = runCatching {
                val uri = URI(embedUrl)
                uri.scheme + "://" + uri.host
            }.getOrDefault("https://abyssplayer.com")
            val streamHeaders = mapOf("Referer" to embedUrl, "Origin" to origin)
            videoUrls.forEach { (url, type) ->
                callback(
                    newExtractorLink("$label", "$label", url, type = type) {
                        this.quality = Qualities.Unknown.value
                        this.referer = embedUrl
                        this.headers = streamHeaders
                    }
                )
            }
            true
        } catch (_: Exception) {
            fallbackAbyss(embedUrl, refererUrl, subtitleCallback, callback)
        }
    }

    private suspend fun fallbackAbyss(
        embedUrl: String,
        refererUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        return try {
            loadExtractor(embedUrl, refererUrl, subtitleCallback, callback)
            true
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val isMovieData = data.contains("d21.team")
        val reqHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
            "Referer" to if (isMovieData) "$movieUrl/" else "$seriesUrl/"
        )

        val doc = app.get(data, headers = reqHeaders).document

        val playerElements = doc.select("#player-list li a")
        val playerList = if (playerElements.isNotEmpty()) {
            playerElements.mapNotNull { a ->
                val playerUrl = a.attr("data-url").ifBlank { a.attr("href") }
                if (playerUrl.isNotBlank()) {
                    val name = a.attr("data-server").ifBlank { a.text().trim() }.ifBlank { "Server" }
                    Pair(name, playerUrl)
                } else null
            }
        } else {
            val iframeSrc = doc.selectFirst("iframe#main-player")?.attr("src")
                ?: doc.selectFirst("iframe[src*='videonode']")?.attr("src")
            if (!iframeSrc.isNullOrBlank()) {
                listOf(Pair("Main", iframeSrc))
            } else emptyList()
        }

        // Prioritize Hydrax servers first
        val sortedPlayerList = playerList.sortedByDescending { (name, url) ->
            name.contains("hydrax", ignoreCase = true) || url.contains("hydrax", ignoreCase = true)
        }

        var foundAny = false

        for ((serverName, playerUrl) in sortedPlayerList) {
            try {
                val match = Regex("""/iframe3/([^/]+)/([^/?&]+)""").find(playerUrl)
                if (match != null) {
                    val host = match.groupValues[1]
                    val id = match.groupValues[2]

                    val postRes = app.post(
                        "https://videonode.de/api.php",
                        headers = mapOf(
                            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
                            "Content-Type" to "application/x-www-form-urlencoded",
                            "Referer" to playerUrl,
                            "Origin" to "https://videonode.de"
                        ),
                        data = mapOf("host" to host, "id" to id)
                    ).text

                    val embedUrl = try { JSONObject(postRes).optString("embedUrl") } catch (e: Exception) { null }
                    if (!embedUrl.isNullOrBlank()) {
                        if (host.equals("hydrax", ignoreCase = true) || embedUrl.contains("abyssplayer") || embedUrl.contains("playhydrax")) {
                            val hydraxFound = extractAbyssPlayer(embedUrl, playerUrl, subtitleCallback, callback)
                            if (hydraxFound) {
                                foundAny = true
                            }
                        } else if (embedUrl.contains("playcdn.de")) {
                            val slug = embedUrl.substringAfterLast("/").substringBefore("?")
                            val verifyRes = app.get(
                                "https://playcdn.de/verify/$slug",
                                headers = mapOf(
                                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
                                    "Referer" to embedUrl,
                                    "X-Requested-With" to "XMLHttpRequest"
                                )
                            ).text

                            val fileUrl = try { JSONObject(verifyRes).optString("fileUrl") } catch (e: Exception) { null }
                            if (!fileUrl.isNullOrBlank()) {
                                try {
                                    val m3u8Links = com.lagradost.cloudstream3.utils.M3u8Helper.generateM3u8(
                                        this.name,
                                        fileUrl,
                                        "https://playcdn.de/"
                                    )
                                    if (m3u8Links.isNotEmpty()) {
                                        m3u8Links.forEach { callback(it) }
                                    } else {
                                        callback(
                                            newExtractorLink(
                                                this.name,
                                                "$name ($serverName)",
                                                fileUrl,
                                                type = ExtractorLinkType.M3U8
                                            ) {
                                                this.referer = "https://playcdn.de/"
                                            }
                                        )
                                    }
                                } catch (e: Exception) {
                                    callback(
                                        newExtractorLink(
                                            this.name,
                                            "$name ($serverName)",
                                            fileUrl,
                                            type = ExtractorLinkType.M3U8
                                        ) {
                                            this.referer = "https://playcdn.de/"
                                        }
                                    )
                                }
                                foundAny = true
                            }
                        } else {
                            loadExtractor(embedUrl, playerUrl, subtitleCallback, callback)
                            foundAny = true
                        }
                    }
                } else {
                    loadExtractor(playerUrl, data, subtitleCallback, callback)
                    foundAny = true
                }
            } catch (e: Exception) {
                // Abaikan server bermasalah, lanjutkan ke server berikutnya
            }
        }

        return foundAny
    }
}
