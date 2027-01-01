package com.indo

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.newExtractorLink
import com.lagradost.nicehttp.JsonAsString
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.nodes.Element
import java.net.URLEncoder
import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class PusatFilm : MainAPI() {
    override var mainUrl = "https://new3.pusatfilm21info.com"
    override var name = "Pusat Film"
    override val hasMainPage = true
    override var lang = "id"
    override val hasDownloadSupport = false
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

    private val headers = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
        "Referer" to "$mainUrl/"
    )

    private val siteHost = URI(mainUrl).host.lowercase()

    private fun isSiteUrl(raw: String): Boolean {
        return runCatching {
            val uri = URI(raw.trim())
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host?.equals(siteHost, ignoreCase = true) == true &&
                uri.userInfo == null &&
                (uri.port == -1 || uri.port == 443)
        }.getOrDefault(false)
    }

    private fun fixSiteUrl(raw: String): String? {
        val fixed = fixUrlNull(raw.trim()) ?: return null
        return fixed.takeIf { isSiteUrl(it) }
    }

    private fun fixPosterUrl(raw: String): String? {
        val fixed = fixUrlNull(raw.trim()) ?: return null
        val uri = runCatching { URI(fixed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) ||
            uri.userInfo != null ||
            (uri.port != -1 && uri.port != 443)) {
            return null
        }
        return fixed.takeIf {
            host == siteHost ||
                host == "assets.pusatfilm21info.com" ||
                host == "image.tmdb.org"
        }
    }

    private fun isAllowedPlaybackHost(hostValue: String): Boolean {
        val host = hostValue.lowercase().trimEnd('.')
        fun matches(domain: String): Boolean = host == domain || host.endsWith(".$domain")
        val labels = host.split(".")
        return matches("kotakajaib.me") ||
            matches("playhydrax.com") ||
            matches("abyssplayer.com") ||
            matches("streamtape.com") ||
            matches("streamtape.to") ||
            matches("streamtape.net") ||
            matches("streamtape.xyz") ||
            matches("gdriveplayer.to") ||
            matches("gdriveplayerapi.com") ||
            matches("gdriveplayer.app") ||
            matches("gdriveplayer.fun") ||
            matches("gdriveplayer.io") ||
            matches("gdriveplayer.me") ||
            matches("gdriveplayer.biz") ||
            matches("gdriveplayer.org") ||
            matches("gdriveplayer.us") ||
            matches("gdriveplayer.co") ||
            matches("databasegdriveplayer.co") ||
            labels.contains("abysscdn")
    }

    private fun isSafeMediaUrl(raw: String): Boolean {
        return runCatching {
            val uri = URI(raw.trim())
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return@runCatching false
            if (scheme != "https" && scheme != "http") return@runCatching false
            if (uri.userInfo != null || (uri.port != -1 && uri.port != 80 && uri.port != 443)) {
                return@runCatching false
            }
            if (host == "localhost" || host.endsWith(".localhost") ||
                host.endsWith(".local") || host.endsWith(".internal") ||
                host.contains(":")) {
                return@runCatching false
            }
            val octets = host.split(".").map { it.toIntOrNull() }
            if (octets.size == 4 && octets.all { it != null && it in 0..255 }) {
                val a = octets[0]!!
                val b = octets[1]!!
                if (a == 0 || a == 10 || a == 127 || a >= 224 ||
                    (a == 169 && b == 254) ||
                    (a == 172 && b in 16..31) ||
                    (a == 192 && b == 168)) {
                    return@runCatching false
                }
            }
            val blocked = listOf(
                "youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com",
                "doubleclick.net", "googletagmanager.com", "google-analytics.com",
                "googlesyndication.com", "facebook.com", "facebook.net"
            )
            blocked.none { host == it || host.endsWith(".$it") }
        }.getOrDefault(false)
    }

    private fun qualityFromHints(vararg values: String?): Int {
        val text = values.filterNotNull().joinToString(" ").lowercase()
        if (text.contains("4k") || text.contains("uhd") || text.contains("2160")) return 2160
        if (text.contains("full hd") || text.contains("full-hd") || text.contains("fhd")) return 1080
        val dimensions = Regex("""(?:\d{3,4})\s*[x×]\s*(2160|1440|1080|720|480|360|240|144)""")
            .find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (dimensions != null) return dimensions
        val match = Regex("""(?<!\d)(1440|1080|720|480|360|240|144)\s*p?(?!\d)""")
            .find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (match != null) return match
        if (Regex("""\bhd\b""").containsMatchIn(text)) return 720
        if (Regex("""\bsd\b""").containsMatchIn(text)) return 480
        return Qualities.Unknown.value
    }


    override val mainPage = mainPageOf(
        "$mainUrl/movie?sort=release" to "Film Terbaru",
        "$mainUrl/series?sort=release" to "Serial TV Terbaru",
        "$mainUrl/movie?sort=popular" to "Film Populer",
        "$mainUrl/series?sort=popular" to "Serial Populer",
        "$mainUrl/movie?sort=rating" to "Rating Tertinggi",
        "$mainUrl/country/indonesia" to "Film & Serial Indonesia"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val base = request.data
        val url = if (page <= 1) {
            base
        } else {
            if (base.contains("?")) "$base&page=$page" else "$base?page=$page"
        }

        require(isSiteUrl(url)) { "Invalid PusatFilm URL" }
        val doc = app.get(url, headers = headers).document
        val seenUrls = mutableSetOf<String>()
        val items = doc.select(".card-grid a[href*='/movie/'], .card-grid a[href*='/series/'], a[href*='/movie/'], a[href*='/series/']").mapNotNull {
            if (it.parents().any { p -> p.attr("aria-roledescription") == "slide" }) return@mapNotNull null
            val href = it.attr("href").trim()
            if (href.isBlank() || seenUrls.contains(href)) return@mapNotNull null
            val img = it.selectFirst("img") ?: return@mapNotNull null
            seenUrls.add(href)
            toSearchResponse(it)
        }
        return newHomePageResponse(request.name, items)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$mainUrl/search?q=$encoded"
        val doc = app.get(url, headers = headers).document
        val seenUrls = mutableSetOf<String>()
        return doc.select("a[href*='/movie/'], a[href*='/series/']").mapNotNull {
            val href = it.attr("href").trim()
            if (href.isBlank() || seenUrls.contains(href)) return@mapNotNull null
            if (it.selectFirst("img") == null) return@mapNotNull null
            seenUrls.add(href)
            toSearchResponse(it)
        }
    }

    private fun cleanTitle(raw: String): String {
        return raw.replace(Regex("""^Nonton\s+(?:Film|Serial)?\s*(?:sub\s*indo(?:nesia)?)?\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:sub\s*indo(?:nesia)?|subtitle\s*indonesia)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*[|/]\s*PUSATFILM21.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '|', '/')
            .trim()
    }

    private fun toSearchResponse(element: Element): SearchResponse? {
        val rawHref = element.attr("href").trim()
        if (rawHref.isBlank() || rawHref.startsWith("#")) return null
        val href = fixSiteUrl(rawHref) ?: return null

        val img = element.selectFirst("img")
        val poster = img?.attr("src")?.ifBlank { null }
            ?: img?.attr("data-src")?.ifBlank { null }
            ?: img?.attr("data-lazy-src")?.ifBlank { null }

        val titleEl = element.selectFirst("h2, h3, h4, p.truncate, p[class*='text-text-primary']")
        val rawTitle = titleEl?.text()?.ifBlank { null }
            ?: img?.attr("alt")?.ifBlank { null }
            ?: element.text().trim()
        var title = cleanTitle(rawTitle)
        if (title.isBlank() || title.equals("Film", ignoreCase = true) || title.equals("Serial", ignoreCase = true)) {
            val alt = img?.attr("alt")?.ifBlank { null }
            if (!alt.isNullOrBlank() && !alt.equals("Film", ignoreCase = true) && !alt.equals("Serial", ignoreCase = true)) {
                title = cleanTitle(alt)
            }
        }
        if (title.isBlank()) return null

        val isSeries = href.contains("/series/")

        return if (isSeries) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                this.posterUrl = poster?.let { fixPosterUrl(it) }
            }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) {
                this.posterUrl = poster?.let { fixPosterUrl(it) }
            }
        }
    }

    override suspend fun load(url: String): LoadResponse {
        val doc = app.get(url, headers = headers).document

        val rawTitle = doc.selectFirst("h1 img[alt]")?.attr("alt")?.ifBlank { null }
            ?: doc.selectFirst("h1 span[class*='text-4xl'], h1 span[class*='font-black']")?.text()?.ifBlank { null }
            ?: doc.selectFirst("h1")?.text()?.ifBlank { null }
            ?: doc.selectFirst("meta[property='og:title']")?.attr("content")?.ifBlank { null }
            ?: name
        val title = cleanTitle(rawTitle)

        val pageHtml = doc.html()

        val poster = doc.selectFirst("meta[property='og:image']")?.attr("content")?.ifBlank { null }
            ?: doc.selectFirst("img[src*='tmdb.org']")?.attr("src")?.ifBlank { null }
            ?: doc.selectFirst("img.poster")?.attr("src")?.ifBlank { null }
            ?: Regex(""""posterPath"\s*:\s*"([^"\\]+)"""").find(pageHtml)?.groupValues?.getOrNull(1)?.let { "https://image.tmdb.org/t/p/w500$it" }

        val backdrop = doc.selectFirst("meta[property='og:image']")?.attr("content")?.ifBlank { null }

        val plot = doc.selectFirst("meta[property='og:description']")?.attr("content")?.trim()
            ?: doc.selectFirst("p.leading-relaxed, .synopsis, [itemprop='description']")?.text()?.trim()

        val year = Regex("""\b(19\d{2}|20\d{2})\b""").find(rawTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("""\b(19\d{2}|20\d{2})\b""").find(doc.select(".text-sm, .meta").text())?.groupValues?.getOrNull(1)?.toIntOrNull()

        val tags = doc.select("a[href*='/genre/']").map { it.text().trim() }.filter { it.isNotBlank() }

        val voteAvg = Regex(""""voteAverage"\s*:\s*"([0-9.]+)"""").find(pageHtml)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val score = Score.from10(voteAvg)

        val isSeries = url.contains("/series/")

        return if (isSeries) {
            val seriesSlug = url.substringAfter("/series/").substringBefore("/").substringBefore("?")
            val nextFEpisodes = extractSeasonsFromHtml(pageHtml, seriesSlug)

            val episodes = if (nextFEpisodes.isNotEmpty()) {
                nextFEpisodes
            } else {
                doc.select("a[href*='/season/'][href*='/episode/']").mapNotNull { a ->
                    val epHref = a.attr("href").ifBlank { return@mapNotNull null }
                    val epUrl = fixSiteUrl(epHref) ?: return@mapNotNull null
                    val epText = a.text().trim()

                    val sMatch = Regex("""/season/(\d+)""", RegexOption.IGNORE_CASE).find(epHref)
                        ?: Regex("""S(\d+)""", RegexOption.IGNORE_CASE).find(epText)
                    val eMatch = Regex("""/episode/(\d+)""", RegexOption.IGNORE_CASE).find(epHref)
                        ?: Regex("""E(\d+)""", RegexOption.IGNORE_CASE).find(epText)

                    val sNum = sMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
                    val eNum = eMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

                    val titleMatch = Regex("""\b\d+m\s*(.+)$""").find(epText)?.groupValues?.getOrNull(1)?.trim()
                    val rawEpName = titleMatch?.ifBlank { null }
                        ?: (if (eNum != null) "Episode $eNum" else epText.ifBlank { "Episode" })
                    val epName = cleanTitle(rawEpName)

                    newEpisode(epUrl) {
                        this.name = epName
                        this.season = sNum
                        this.episode = eNum
                    }
                }
            }

            val finalEpisodes = if (episodes.isEmpty()) {
                listOf(
                    newEpisode(url) {
                        this.name = "Episode 1"
                        this.season = 1
                        this.episode = 1
                    }
                )
            } else {
                episodes
            }

            newTvSeriesLoadResponse(title, url, TvType.TvSeries, finalEpisodes) {
                this.posterUrl = poster?.let { fixUrlNull(it) }
                this.backgroundPosterUrl = backdrop?.let { fixPosterUrl(it) }
                this.plot = plot
                this.year = year
                this.tags = tags
                this.score = score
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster?.let { fixUrlNull(it) }
                this.backgroundPosterUrl = backdrop?.let { fixUrlNull(it) }
                this.plot = plot
                this.year = year
                this.tags = tags
                this.score = score
            }
        }
    }

    private fun extractSeasonsFromHtml(html: String, seriesSlug: String): List<Episode> {
        val pushRegex = Regex("""self\.__next_f\.push\(\[1,"([\s\S]*?)"\]\)""")
        for (match in pushRegex.findAll(html)) {
            val rawChunk = match.groupValues[1]
            if (rawChunk.contains("seasons") && rawChunk.contains("seriesSlug")) {
                val unescaped = rawChunk.replace("\\\"", "\"").replace("\\\\", "\\")
                val seasonsIdx = unescaped.indexOf("\"seasons\":[")
                if (seasonsIdx == -1) continue

                val start = seasonsIdx + "\"seasons\":".length
                var depth = 0
                var inString = false
                var escape = false
                var end = -1

                for (i in start until unescaped.length) {
                    val c = unescaped[i]
                    if (escape) {
                        escape = false
                        continue
                    }
                    if (c == '\\') {
                        escape = true
                        continue
                    }
                    if (c == '"') {
                        inString = !inString
                        continue
                    }
                    if (!inString) {
                        if (c == '[') depth++
                        else if (c == ']') {
                            depth--
                            if (depth == 0) {
                                end = i + 1
                                break
                            }
                        }
                    }
                }

                if (end != -1) {
                    try {
                        val seasonsJson = unescaped.substring(start, end)
                        val seasonsArray = JSONArray(seasonsJson)
                        val episodeList = mutableListOf<Episode>()

                        for (sIdx in 0 until seasonsArray.length()) {
                            val seasonObj = seasonsArray.optJSONObject(sIdx) ?: continue
                            val sNum = seasonObj.optInt("number", sIdx + 1)
                            val episodesArray = seasonObj.optJSONArray("episodes") ?: continue

                            for (eIdx in 0 until episodesArray.length()) {
                                val epObj = episodesArray.optJSONObject(eIdx) ?: continue
                                val eNum = epObj.optInt("number", eIdx + 1)
                                val rawEpName = epObj.optString("name", "").ifBlank { "Episode $eNum" }
                                val epName = cleanTitle(rawEpName).ifBlank { "Episode $eNum" }
                                val epOverview = epObj.optString("overview", "").ifBlank { null }
                                val stillPath = epObj.optString("stillPath", "")
                                val stillUrl = if (stillPath.isNotBlank()) "https://image.tmdb.org/t/p/w500$stillPath" else null
                                val embedUrl = epObj.optString("embedUrl", "")

                                val baseEpUrl = fixUrl("/series/$seriesSlug/season/$sNum/episode/$eNum")
                                val data = if (embedUrl.isNotBlank()) "$baseEpUrl#embedUrl=$embedUrl" else baseEpUrl

                                episodeList.add(newEpisode(data) {
                                    this.name = epName
                                    this.season = sNum
                                    this.episode = eNum
                                    this.posterUrl = stillUrl?.let { fixPosterUrl(it) }
                                    this.description = epOverview
                                })
                            }
                        }
                        if (episodeList.isNotEmpty()) {
                            return episodeList
                        }
                    } catch (_: Exception) {}
                }
            }
        }
        return emptyList()
    }

    private data class PlaybackIds(
        val titleId: String,
        val episodeId: String?
    )

    private data class PlaybackSource(
        val url: String,
        val quality: Int = Qualities.Unknown.value
    )

    private fun unescapePlaybackPayload(value: String): String {
        return value
            .replace("\\u0026", "&")
            .replace("\\u003a", ":")
            .replace("\\u002f", "/")
            .replace("\\u002F", "/")
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .replace("\\\"", "\"")
    }

    private fun normalizePlaybackUrl(raw: String): String? {
        var value = raw.trim()
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .replace("&amp;", "&")
        if (value.startsWith("//")) value = "https:$value"
        if (!value.startsWith("https://", true) && !value.startsWith("http://", true)) return null

        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!isSafeMediaUrl(value)) return null
        return uri.toString()
    }

    private fun extractObjectAfterKey(raw: String, key: String): String? {
        val keyIndex = raw.indexOf("\"$key\"")
        if (keyIndex == -1) return null
        val braceStart = raw.indexOf('{', keyIndex + key.length + 2)
        if (braceStart == -1) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in braceStart until raw.length) {
            val c = raw[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\') {
                if (inString) escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                if (c == '}') {
                    depth--
                    if (depth == 0) return raw.substring(braceStart, i + 1)
                }
            }
        }
        return null
    }

    private fun extractCurrentEmbedUrls(
        pageText: String,
        episodeId: String?
    ): List<PlaybackSource> {
        val raw = unescapePlaybackPayload(pageText)
        val candidates = linkedMapOf<String, Int>()
        val trailerPattern = Regex(
            """"(?:type|name|label|title|category)"\s*:\s*"[^"]*(?:trailer|teaser)[^"]*"|"isTrailer"\s*:\s*true""",
            RegexOption.IGNORE_CASE
        )
        val playerContextPattern = Regex(
            """(?:player|playback|watch|gate|stream|video|embed|source|server|episode)""",
            RegexOption.IGNORE_CASE
        )
        val specificKeys = setOf(
            "embedurl", "iframeurl", "videourl", "playerurl", "streamurl",
            "sourceurl", "fileurl", "downloadurl"
        )

        fun add(rawUrl: String?, context: String, explicitPlayerField: Boolean = false) {
            if (rawUrl.isNullOrBlank() || trailerPattern.containsMatchIn(context)) return
            val normalized = normalizePlaybackUrl(rawUrl) ?: return
            val path = runCatching { URI(normalized).path.orEmpty() }.getOrDefault("")
            val directMedia = Regex("""(?i)\.(?:m3u8|mp4|m4v|mpd)$""").containsMatchIn(path)
            val host = runCatching { URI(normalized).host.orEmpty().lowercase() }.getOrDefault("")
            val knownProvider = listOf(
                "streamtape", "vikingfile", "kotakajaib", "hydrax", "abyssplayer",
                "gdriveplayer", "dood", "filemoon", "mp4upload", "mixdrop",
                "streamwish", "streamlare", "vidhide", "voe", "upstream", "streamsb"
            ).any { host.contains(it) }
            if (explicitPlayerField || directMedia || knownProvider || playerContextPattern.containsMatchIn(context)) {
                val quality = qualityFromHints(context, normalized)
                val oldQuality = candidates[normalized] ?: Qualities.Unknown.value
                if (quality != Qualities.Unknown.value && (oldQuality == Qualities.Unknown.value || quality > oldQuality)) {
                    candidates[normalized] = quality
                } else if (!candidates.containsKey(normalized)) {
                    candidates[normalized] = oldQuality
                }
            }
        }

        val propertyPattern = Regex(
            """"(embedUrl|iframeUrl|videoUrl|playerUrl|streamUrl|sourceUrl|fileUrl|downloadUrl|url|src|file|source|link)"\s*:\s*"([^"]+)"""",
            RegexOption.IGNORE_CASE
        )
        val propertyMatches = propertyPattern.findAll(raw).toList()
        val episodePattern = episodeId?.takeIf { it.isNotBlank() }?.let { id ->
            Regex("\"episodeId\"\\s*:\\s*(?:\"" + Regex.escape(id) + "\"|" + Regex.escape(id) + ")")
        }
        val orderedPropertyMatches = if (episodePattern == null) {
            propertyMatches
        } else {
            propertyMatches.sortedBy { match ->
                val contextStart = maxOf(0, match.range.first - 320)
                val contextEnd = minOf(raw.length, match.range.last + 321)
                if (episodePattern.containsMatchIn(raw.substring(contextStart, contextEnd))) 0 else 1
            }
        }
        orderedPropertyMatches.forEach { match ->
            val key = match.groupValues.getOrNull(1)?.lowercase().orEmpty()
            val value = match.groupValues.getOrNull(2) ?: return@forEach
            val contextStart = maxOf(0, match.range.first - 320)
            val contextEnd = minOf(raw.length, match.range.last + 321)
            add(value, raw.substring(contextStart, contextEnd), key in specificKeys)
        }

        val iframePattern = Regex(
            """<iframe\b[^>]*(?:src|data-src|data-lazy-src|data-url)=["']([^"']+)["'][^>]*>""",
            RegexOption.IGNORE_CASE
        )
        iframePattern.findAll(raw).forEach { match ->
            val contextStart = maxOf(0, match.range.first - 240)
            val contextEnd = minOf(raw.length, match.range.last + 241)
            add(match.groupValues.getOrNull(1), raw.substring(contextStart, contextEnd), true)
        }

        val mediaElementPattern = Regex(
            """<(?:video|source)\b[^>]*(?:src|data-src|data-url)=["']([^"']+)["'][^>]*>""",
            RegexOption.IGNORE_CASE
        )
        mediaElementPattern.findAll(raw).forEach { match ->
            val contextStart = maxOf(0, match.range.first - 240)
            val contextEnd = minOf(raw.length, match.range.last + 241)
            add(match.groupValues.getOrNull(1), raw.substring(contextStart, contextEnd), true)
        }

        val plainUrlPattern = Regex("""https?://[^"'<>\s]+""", RegexOption.IGNORE_CASE)
        plainUrlPattern.findAll(raw).forEach { match ->
            val value = match.value.trimEnd(',', ';', ')', ']', '}')
            val host = runCatching { URI(value).host.orEmpty().lowercase() }.getOrDefault("")
            val path = runCatching { URI(value).path.orEmpty() }.getOrDefault("")
            val knownProvider = listOf(
                "streamtape", "vikingfile", "kotakajaib", "hydrax", "abyssplayer",
                "gdriveplayer", "dood", "filemoon", "mp4upload", "mixdrop",
                "streamwish", "streamlare", "vidhide", "voe", "upstream", "streamsb"
            ).any { host.contains(it) }
            val directMedia = Regex("""(?i)\.(?:m3u8|mp4|m4v|mpd)$""").containsMatchIn(path)
            if (knownProvider || directMedia) {
                val contextStart = maxOf(0, match.range.first - 220)
                val contextEnd = minOf(raw.length, match.range.last + 221)
                add(value, raw.substring(contextStart, contextEnd), true)
            }
        }

        return candidates.map { (url, quality) -> PlaybackSource(url, quality) }
    }

    private fun extractPlaybackIds(pageText: String): PlaybackIds? {
        val raw = unescapePlaybackPayload(pageText)
        val objects = listOfNotNull(
            extractObjectAfterKey(raw, "watch"),
            extractObjectAfterKey(raw, "gate")
        )
        for (objectText in objects) {
            val obj = runCatching { JSONObject(objectText) }.getOrNull() ?: continue
            val titleId = obj.opt("titleId")?.toString()?.takeIf { it.matches(Regex("\\d+")) }
                ?: continue
            val episodeId = obj.opt("episodeId")?.toString()
                ?.takeUnless { it.isNullOrBlank() || it == "null" }
            return PlaybackIds(titleId, episodeId)
        }
        val titleId = Regex("""(?:/api/download\?titleId=|"titleId"\s*:\s*)(\d+)""")
            .find(raw)?.groupValues?.getOrNull(1) ?: return null
        return PlaybackIds(titleId, null)
    }

    private suspend fun requestPlaybackEmbeds(pageUrl: String, ids: PlaybackIds): List<PlaybackSource> {
        return try {
            val episodeValue = ids.episodeId ?: "null"
            val actionPayload = "[" + ids.titleId + "," + episodeValue + "]"
            val response = app.post(
                pageUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36",
                    "Next-Action" to "60225cb4388cd0763a1a0b5c816602934252d11602",
                    "Content-Type" to "text/plain;charset=UTF-8",
                    "Accept" to "text/x-component",
                    "Origin" to mainUrl,
                    "Referer" to pageUrl
                ),
                json = JsonAsString(actionPayload)
            ).text
            extractCurrentEmbedUrls(response, ids.episodeId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun requestLegacyPlaybackEmbeds(pageUrl: String, ids: PlaybackIds): List<PlaybackSource> {
        return try {
            val query = buildString {
                append("$mainUrl/api/download?titleId=")
                append(URLEncoder.encode(ids.titleId, "UTF-8"))
                if (!ids.episodeId.isNullOrBlank()) {
                    append("&episodeId=")
                    append(URLEncoder.encode(ids.episodeId, "UTF-8"))
                }
            }
            val response = app.get(
                query,
                headers = headers + mapOf("Referer" to pageUrl)
            ).text
            extractCurrentEmbedUrls(response, ids.episodeId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun extractHlsVariants(
        masterUrl: String,
        refererUrl: String
    ): List<PlaybackSource> {
        val fallback = PlaybackSource(masterUrl, qualityFromHints(masterUrl))
        return try {
            val playlist = app.get(
                masterUrl,
                headers = mapOf(
                    "Referer" to refererUrl,
                    "User-Agent" to headers["User-Agent"].orEmpty()
                )
            ).text
            if (!playlist.contains("#EXT-X-STREAM-INF", true)) return listOf(fallback)

            val lines = playlist.lines()
            val variants = linkedMapOf<String, Int>()
            for (index in lines.indices) {
                val line = lines[index].trim()
                if (!line.startsWith("#EXT-X-STREAM-INF", true)) continue
                val height = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val name = Regex("""NAME=["']?([^"',]+)""", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)
                val quality = height ?: qualityFromHints(name, line)
                val variantLine = lines.drop(index + 1)
                    .firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }
                    ?: continue
                val variantUrl = runCatching {
                    URI(masterUrl).resolve(variantLine.trim()).toString()
                }.getOrNull() ?: continue
                if (isSafeMediaUrl(variantUrl)) variants[variantUrl] = quality
            }
            if (variants.isEmpty()) listOf(fallback)
            else variants.map { PlaybackSource(it.key, it.value) }
        } catch (_: Exception) {
            listOf(fallback)
        }
    }

    private suspend fun extractVikingFile(
        embedUrl: String,
        refererUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        return try {
            val response = app.get(
                embedUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36",
                    "Referer" to refererUrl
                )
            )
            val html = response.text
            val doc = response.document
            val media = linkedMapOf<String, PlaybackSource>()

            fun resolveMedia(raw: String?): String? {
                if (raw.isNullOrBlank()) return null
                val cleaned = raw.trim()
                    .replace("\\/", "/")
                    .replace("\\u0026", "&")
                    .replace("&amp;", "&")
                    .replace("\\u002F", "/")
                val absolute = runCatching { URI(embedUrl).resolve(cleaned).toString() }.getOrNull() ?: return null
                if (!isSafeMediaUrl(absolute)) return null
                val lower = absolute.substringBefore("?").lowercase()
                return absolute.takeIf {
                    lower.endsWith(".m3u8") || lower.endsWith(".mp4") ||
                        lower.endsWith(".m4v") || lower.endsWith(".mpd")
                }
            }

            fun addMedia(raw: String?, hint: String?) {
                val url = resolveMedia(raw) ?: return
                val quality = qualityFromHints(hint, url)
                val previous = media[url]
                if (previous == null ||
                    (previous.quality == Qualities.Unknown.value && quality != Qualities.Unknown.value) ||
                    (quality != Qualities.Unknown.value && quality > previous.quality)) {
                    media[url] = PlaybackSource(url, quality)
                }
            }

            doc.select("video[src], video source[src], source[src], video[data-src], source[data-src]").forEach { element ->
                addMedia(
                    element.attr("src").ifBlank { element.attr("data-src") },
                    element.attr("label") + " " + element.attr("res") + " " + element.parent()?.outerHtml().orEmpty()
                )
            }

            val mediaPattern = Regex(
                """(?i)["'](?:file|src|url)["']\s*[:=]\s*["']([^"']+\.(?:m3u8|mp4|m4v|mpd)(?:\?[^"']*)?)["']"""
            )
            mediaPattern.findAll(html).forEach { match ->
                val contextStart = maxOf(0, match.range.first - 240)
                val contextEnd = minOf(html.length, match.range.last + 241)
                addMedia(match.groupValues.getOrNull(1), html.substring(contextStart, contextEnd))
            }

            doc.select("track[src][kind*=sub], track[src][label]").forEach { track ->
                val subUrl = runCatching { URI(embedUrl).resolve(track.attr("src")).toString() }.getOrNull()
                    ?: return@forEach
                if (!isSafeMediaUrl(subUrl)) return@forEach
                val label = track.attr("label").ifBlank { track.attr("srclang").ifBlank { "Subtitle" } }
                subtitleCallback(newSubtitleFile(label, subUrl))
            }

            var emitted = false
            for (source in media.values) {
                val type = when {
                    source.url.substringBefore("?").endsWith(".m3u8", true) -> ExtractorLinkType.M3U8
                    source.url.substringBefore("?").endsWith(".mpd", true) -> ExtractorLinkType.DASH
                    else -> ExtractorLinkType.VIDEO
                }
                val variants = if (type == ExtractorLinkType.M3U8) {
                    extractHlsVariants(source.url, embedUrl)
                } else listOf(source)
                for (variant in variants) {
                    val quality = if (variant.quality != Qualities.Unknown.value) variant.quality else source.quality
                    callback(
                        newExtractorLink("VikingFile", "VikingFile", variant.url, type = type) {
                            this.quality = quality
                            this.referer = embedUrl
                            this.headers = mapOf("Referer" to embedUrl)
                        }
                    )
                    emitted = true
                }
            }
            emitted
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
        val pageUrl = data.substringBefore("#")
        if (!isSiteUrl(pageUrl)) return false
        var foundAny = false
        val seenEmbedUrls = linkedSetOf<String>()
        val seenLinkUrls = linkedSetOf<String>()
        val trackingCallback: (ExtractorLink) -> Unit = { link ->
            if (seenLinkUrls.add(link.url)) {
                if (link.quality == Qualities.Unknown.value) {
                    val inferredQuality = qualityFromHints(link.name, link.source, link.url)
                    if (inferredQuality != Qualities.Unknown.value) link.quality = inferredQuality
                }
                foundAny = true
                callback(link)
            }
        }
        suspend fun dispatchEmbed(rawUrl: String, sourceQuality: Int = Qualities.Unknown.value) {
            val embedUrl = normalizePlaybackUrl(rawUrl) ?: return
            val sourceCallback: (ExtractorLink) -> Unit = { link ->
                if (link.quality == Qualities.Unknown.value && sourceQuality != Qualities.Unknown.value) {
                    link.quality = sourceQuality
                }
                trackingCallback(link)
            }
            if (!seenEmbedUrls.add(embedUrl)) return
            try {
                val mediaPath = runCatching { URI(embedUrl).path.orEmpty() }.getOrDefault("")
                val directType = when {
                    mediaPath.endsWith(".m3u8", true) -> ExtractorLinkType.M3U8
                    mediaPath.endsWith(".mpd", true) -> ExtractorLinkType.DASH
                    mediaPath.endsWith(".mp4", true) || mediaPath.endsWith(".m4v", true) -> ExtractorLinkType.VIDEO
                    else -> null
                }
                if (directType != null) {
                    trackingCallback(
                        newExtractorLink("PusatFilm", "PusatFilm", embedUrl, type = directType) {
                            this.quality = if (sourceQuality != Qualities.Unknown.value) sourceQuality else qualityFromHints(embedUrl)
                            this.referer = pageUrl
                            this.headers = mapOf("Referer" to pageUrl)
                        }
                    )
                    return
                }
                val share = Regex("""kotakajaib\.me/(?:embed|file)/([a-zA-Z0-9_-]+)""")
                    .find(embedUrl)?.groupValues?.getOrNull(1)
                when {
                    !share.isNullOrBlank() ->
                        extractKotakAjaib(share, pageUrl, subtitleCallback, sourceCallback)
                    embedUrl.contains("playhydrax.com", ignoreCase = true) ||
                        embedUrl.contains("abyssplayer.com", ignoreCase = true) ->
                        extractAbyss(embedUrl, pageUrl, subtitleCallback, sourceCallback)
                    runCatching { URI(embedUrl).host?.endsWith("vikingfile.com", ignoreCase = true) == true }.getOrDefault(false) -> {
                        val extracted = extractVikingFile(embedUrl, pageUrl, subtitleCallback, sourceCallback)
                        if (!extracted) loadExtractor(embedUrl, pageUrl, subtitleCallback, sourceCallback)
                    }
                    else -> loadExtractor(embedUrl, pageUrl, subtitleCallback, sourceCallback)
                }
            } catch (_: Exception) {
                // A failed provider must not stop attempts for the remaining sources.
            }
        }

        val fragmentEmbed = Regex("""#embedUrl=(https?://[^\s]+)""")
            .find(data)?.groupValues?.getOrNull(1)
        if (!fragmentEmbed.isNullOrBlank()) dispatchEmbed(fragmentEmbed)
        val pageText = try {
            app.get(pageUrl, headers = headers).text
        } catch (_: Exception) {
            ""
        }
        if (pageText.isBlank()) return foundAny
        val unescaped = unescapePlaybackPayload(pageText)
        val ids = extractPlaybackIds(unescaped)
        extractCurrentEmbedUrls(unescaped, ids?.episodeId).forEach { dispatchEmbed(it.url, it.quality) }
        if (ids != null) {
            requestPlaybackEmbeds(pageUrl, ids).forEach { dispatchEmbed(it.url, it.quality) }
            requestLegacyPlaybackEmbeds(pageUrl, ids).forEach { dispatchEmbed(it.url, it.quality) }
        }
        return foundAny
    }

    private fun kotakAjaibSourceUrl(share: String, providerId: String, token: String): String? {
        val safeShare = share.trim()
        val safeProvider = providerId.trim().lowercase()
        if (!safeShare.matches(Regex("[a-zA-Z0-9_-]{1,128}"))) return null
        if (!safeProvider.matches(Regex("[a-z0-9][a-z0-9_-]{0,63}"))) return null

        val encodedToken = URLEncoder.encode(token, "UTF-8")
        return "https://kotakajaib.me/embed/$safeShare/source/$safeProvider?t=$encodedToken"
    }

    private suspend fun extractKotakAjaib(
        share: String,
        refererUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ) {
        data class ProviderChoice(val id: String, val quality: Int, val hint: String)

        val shareId = share.trim()
        if (!shareId.matches(Regex("[a-zA-Z0-9_-]{1,128}"))) return

        val embedUrl = "https://kotakajaib.me/embed/$shareId"
        val browserHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
            "Referer" to refererUrl
        )

        val embedResponse = try {
            app.get(embedUrl, headers = browserHeaders)
        } catch (_: Exception) {
            return
        }

        val embedDoc = embedResponse.document
        val playerRoot = embedDoc.selectFirst("#kp")
            ?: embedDoc.selectFirst("[data-token]")
            ?: return
        val token = playerRoot.attr("data-token").ifBlank {
            embedDoc.selectFirst("[data-token]")?.attr("data-token").orEmpty()
        }
        if (token.isBlank()) return

        val providerElements = playerRoot.select("[data-p], [data-provider]").ifEmpty {
            embedDoc.select("[data-p], [data-provider]")
        }

        val providers = providerElements.mapNotNull { element ->
            val id = element.attr("data-p").ifBlank { element.attr("data-provider") }
                .trim().lowercase()
            if (!id.matches(Regex("[a-z0-9][a-z0-9_-]{0,63}"))) return@mapNotNull null

            val hint = listOf(
                id,
                element.text(),
                element.attr("aria-label"),
                element.attr("title"),
                element.attr("data-quality"),
                element.attr("data-resolution"),
                element.attr("data-label"),
                element.attr("data-server"),
                element.attr("data-height")
            ).filter { it.isNotBlank() }.joinToString(" ")

            ProviderChoice(id, qualityFromHints(hint), hint)
        }.distinctBy { it.id }.sortedByDescending { provider ->
            if (provider.quality != Qualities.Unknown.value) {
                provider.quality
            } else {
                when {
                    provider.id.contains("gdrive", true) -> 900
                    provider.id.contains("hydrax", true) || provider.id.contains("abyss", true) -> 850
                    provider.id.contains("streamtape", true) -> 800
                    provider.id.contains("viking", true) -> 780
                    else -> 500
                }
            }
        }

        for (provider in providers) {
            val sourceUrl = kotakAjaibSourceUrl(shareId, provider.id, token) ?: continue
            val sourceResponse = try {
                app.get(
                    sourceUrl,
                    headers = mapOf(
                        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36",
                        "Referer" to embedUrl,
                        "X-Requested-With" to "XMLHttpRequest",
                        "Accept" to "application/json, text/plain, */*"
                    )
                )
            } catch (_: Exception) {
                continue
            }

            val responseText = sourceResponse.text
            if (responseText.isBlank()) continue

            val candidates = linkedMapOf<String, Int>()

            fun addCandidate(raw: String?, hint: String?) {
                if (raw.isNullOrBlank()) return
                val context = hint.orEmpty()
                if (Regex("""(?:trailer|teaser|preview)""", RegexOption.IGNORE_CASE).containsMatchIn(context)) {
                    return
                }

                val cleaned = raw.trim()
                    .trim('"', '\'')
                    .replace("\\/", "/")
                    .replace("\\u0026", "&")
                    .replace("\\u003a", ":")
                    .replace("\\u002f", "/")
                    .replace("&amp;", "&")

                val resolved = runCatching {
                    URI(sourceUrl).resolve(cleaned).toString()
                }.getOrDefault(cleaned)
                val url = normalizePlaybackUrl(resolved) ?: return
                val uri = runCatching { URI(url) }.getOrNull() ?: return
                val host = uri.host.orEmpty().lowercase()
                val path = uri.path.orEmpty().lowercase()

                if (host == "kotakajaib.me" || host == siteHost ||
                    host == "assets.pusatfilm21info.com" || host == "image.tmdb.org") {
                    return
                }
                if (listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".svg", ".css", ".js").any { path.endsWith(it) }) {
                    return
                }

                val quality = qualityFromHints(context, provider.hint, url)
                val previous = candidates[url] ?: Qualities.Unknown.value
                if (quality != Qualities.Unknown.value &&
                    (previous == Qualities.Unknown.value || quality > previous)) {
                    candidates[url] = quality
                } else if (!candidates.containsKey(url)) {
                    candidates[url] = previous
                }
            }

            val sourceKeys = setOf(
                "u", "url", "href", "embed", "embedurl", "iframe", "iframeurl",
                "src", "link", "file", "player", "playerurl", "stream", "streamurl",
                "source", "sourceurl", "videourl", "downloadurl"
            )

            fun collectCandidates(value: Any?, key: String = "", inheritedHint: String = "") {
                when (value) {
                    is JSONObject -> {
                        val localHint = inheritedHint + " " + listOf(
                            "quality", "resolution", "label", "name", "height", "res", "type"
                        ).mapNotNull { field ->
                            value.opt(field)?.takeUnless { it == JSONObject.NULL }?.toString()
                        }.joinToString(" ")

                        val keys = value.keys()
                        while (keys.hasNext()) {
                            val childKey = keys.next()
                            collectCandidates(value.opt(childKey), childKey.lowercase(), localHint)
                        }
                    }
                    is JSONArray -> {
                        for (index in 0 until value.length()) {
                            collectCandidates(value.opt(index), key, inheritedHint)
                        }
                    }
                    is String -> {
                        if (key in sourceKeys) {
                            addCandidate(value, "$inheritedHint $key")
                        }
                    }
                }
            }

            runCatching { collectCandidates(JSONObject(responseText)) }
            if (candidates.isEmpty()) {
                runCatching { collectCandidates(JSONArray(responseText)) }
            }

            sourceResponse.document.select(
                "iframe[src], iframe[data-src], video[src], video[data-src], video source[src], source[src], a[href]"
            ).forEach { element ->
                val raw = when {
                    element.hasAttr("src") -> element.attr("src")
                    element.hasAttr("data-src") -> element.attr("data-src")
                    else -> element.attr("href")
                }
                val hint = listOf(
                    element.text(),
                    element.attr("title"),
                    element.attr("label"),
                    element.attr("class"),
                    element.parent()?.outerHtml().orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" ")
                addCandidate(raw, hint)
            }

            Regex("""https?://[^"'<>\s]+""", RegexOption.IGNORE_CASE)
                .findAll(unescapePlaybackPayload(responseText))
                .forEach { match ->
                    val contextStart = maxOf(0, match.range.first - 240)
                    val contextEnd = minOf(responseText.length, match.range.last + 241)
                    addCandidate(
                        match.value.trimEnd(',', ';', ')', ']', '}'),
                        responseText.substring(contextStart, contextEnd)
                    )
                }

            for ((targetUrl, sourceQuality) in candidates) {
                val qualityAwareCallback: (ExtractorLink) -> Unit = { link ->
                    if (link.quality == Qualities.Unknown.value &&
                        sourceQuality != Qualities.Unknown.value) {
                        link.quality = sourceQuality
                    }
                    callback(link)
                }

                try {
                    val path = runCatching { URI(targetUrl).path.orEmpty() }.getOrDefault("")
                    val directType = when {
                        path.endsWith(".m3u8", true) -> ExtractorLinkType.M3U8
                        path.endsWith(".mpd", true) -> ExtractorLinkType.DASH
                        path.endsWith(".mp4", true) || path.endsWith(".m4v", true) -> ExtractorLinkType.VIDEO
                        else -> null
                    }

                    when {
                        directType != null -> {
                            val variants = if (directType == ExtractorLinkType.M3U8) {
                                extractHlsVariants(targetUrl, embedUrl)
                            } else {
                                listOf(PlaybackSource(targetUrl, sourceQuality))
                            }

                            variants.forEach { variant ->
                                val quality = if (variant.quality != Qualities.Unknown.value) {
                                    variant.quality
                                } else {
                                    sourceQuality
                                }
                                callback(
                                    newExtractorLink(provider.id, provider.id, variant.url, type = directType) {
                                        this.quality = quality
                                        this.referer = embedUrl
                                        this.headers = mapOf("Referer" to embedUrl)
                                    }
                                )
                            }
                        }
                        targetUrl.contains("playhydrax.com", true) ||
                            targetUrl.contains("abyssplayer.com", true) -> {
                            extractAbyss(targetUrl, embedUrl, subtitleCallback, qualityAwareCallback)
                        }
                        runCatching {
                            URI(targetUrl).host?.endsWith("vikingfile.com", true) == true
                        }.getOrDefault(false) -> {
                            val extracted = extractVikingFile(
                                targetUrl,
                                embedUrl,
                                subtitleCallback,
                                qualityAwareCallback
                            )
                            if (!extracted) {
                                loadExtractor(targetUrl, embedUrl, subtitleCallback, qualityAwareCallback)
                            }
                        }
                        else -> {
                            loadExtractor(targetUrl, embedUrl, subtitleCallback, qualityAwareCallback)
                        }
                    }
                } catch (_: Exception) {
                    // Keep processing other advertised servers when one provider is offline.
                }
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

    private suspend fun extractAbyss(
        embedUrl: String,
        refererUrl: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        return try {
            val html = app.get(
                embedUrl,
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/137.0.0.0 Safari/537.36",
                    "Referer" to refererUrl
                )
            ).text
            val encoded = Regex("""(?:const|var|let)\s+datas\s*=\s*["']([^"']+)["']""")
                .find(html)?.groupValues?.getOrNull(1) ?: return false

            extractAbyssSubtitles(encoded, subtitleCallback)
            val media = decodeAbyssMedia(encoded) ?: return false
            val hls = media.get("hls")?.takeIf { it.isJsonObject }?.asJsonObject
            val videoUrls = linkedMapOf<String, Pair<ExtractorLinkType, Int>>()

            fun addVideo(raw: String?, type: ExtractorLinkType, quality: Int = Qualities.Unknown.value) {
                val resolved = raw?.takeIf { it.isNotBlank() }?.let { resolveAbyssUrl(embedUrl, it) } ?: return
                if (!isSafeMediaUrl(resolved)) return
                val inferred = if (quality != Qualities.Unknown.value) quality else qualityFromHints(resolved)
                val old = videoUrls[resolved]
                if (old == null ||
                    (old.second == Qualities.Unknown.value && inferred != Qualities.Unknown.value) ||
                    (inferred != Qualities.Unknown.value && inferred > old.second)) {
                    videoUrls[resolved] = type to inferred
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
                val raw = source.get("file")?.takeUnless { it.isJsonNull }?.asString
                    ?: source.get("url")?.takeUnless { it.isJsonNull }?.asString
                if (raw?.contains(".m3u8", ignoreCase = true) == true) {
                    val hint = listOf("label", "quality", "resolution", "name", "height")
                        .mapNotNull { field -> source.get(field)?.takeUnless { it.isJsonNull }?.toString() }
                        .joinToString(" ")
                    addVideo(raw, ExtractorLinkType.M3U8, qualityFromHints(hint))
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
                    if (base.isNullOrBlank() || path.isNullOrBlank() || base.contains("sssrr.org")) null
                    else resolveAbyssUrl(embedUrl, base.trimEnd('/') + "/" + path.trimStart('/'))
                } else null
                val hint = listOf("label", "quality", "resolution", "name", "height", "res")
                    .mapNotNull { field -> source.get(field)?.takeUnless { it.isJsonNull }?.toString() }
                    .joinToString(" ")
                addVideo(fileUrl ?: directUrl, ExtractorLinkType.VIDEO, qualityFromHints(hint))
            }

            if (videoUrls.isEmpty()) return false
            val origin = runCatching {
                val uri = URI(embedUrl)
                uri.scheme + "://" + uri.host
            }.getOrDefault("https://abyssplayer.com")
            val streamHeaders = mapOf("Referer" to embedUrl, "Origin" to origin)

            var emitted = false
            for ((url, info) in videoUrls) {
                val (type, sourceQuality) = info
                val variants = if (type == ExtractorLinkType.M3U8) {
                    extractHlsVariants(url, embedUrl)
                } else listOf(PlaybackSource(url, sourceQuality))

                for (variant in variants) {
                    val finalQuality = if (variant.quality != Qualities.Unknown.value) variant.quality else sourceQuality
                    callback(
                        newExtractorLink("HydraX", "HydraX", variant.url, type = type) {
                            this.quality = finalQuality
                            this.referer = embedUrl
                            this.headers = streamHeaders
                        }
                    )
                    emitted = true
                }
            }
            emitted
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun extractAbyssSubtitles(enc: String, subtitleCallback: (SubtitleFile) -> Unit) {
        try {
            val rawBytes = android.util.Base64.decode(enc, android.util.Base64.DEFAULT)
            val rawJsonStr = String(rawBytes, Charsets.ISO_8859_1)
            val json = JSONObject(rawJsonStr)
            val md5Id = json.optString("md5_id")
            if (!md5Id.matches(Regex("[a-fA-F0-9]{32}"))) return

            val subs = json.optJSONObject("config")?.optJSONArray("subtitles") ?: return
            for (i in 0 until subs.length()) {
                val subObj = subs.optJSONObject(i) ?: continue
                val subSlug = subObj.optString("slug")
                if (!subSlug.matches(Regex("[a-zA-Z0-9_-]+"))) continue
                val subType = subObj.optString("type", "srt").ifBlank { "srt" }.lowercase()
                if (subType !in setOf("srt", "vtt", "ass", "ssa")) continue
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
}
