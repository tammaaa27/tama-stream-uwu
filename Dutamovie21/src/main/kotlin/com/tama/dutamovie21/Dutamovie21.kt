package com.tama.dutamovie21

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addScore
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.utils.*
import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.jsoup.nodes.Element
import java.net.URLEncoder
import java.net.URI
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class Dutamovie21 : MainAPI() {
    override var mainUrl = "https://dutamovie21.stream"
    override var name = "Dutamovie21"
    override val hasMainPage = true
    override var lang = "id"
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(
        TvType.Movie,
        TvType.TvSeries,
        TvType.Anime,
        TvType.AsianDrama
    )

    private val blockedCategoryNames = setOf(
        "17+", "18+", "r18", "r-18", "nc-17",
        "adult", "adult only", "adult movies", "dewasa", "film dewasa",
        "gay", "lesbian",
        "semi", "film semi", "jav", "jav dm21",
        "bokep", "porn", "pornography"
    )

    override val mainPage = mainPageOf(
        // Country filters intentionally exclude Thailand, China and Philippines.\n        "country/indonesia/page/%d/" to "Indonesia",
        "category/box-office/page/%d/" to "Box Office",
        "category/serial-tv/page/%d/" to "TV Series",
        "action/page/%d/" to "Action",
        "adventure/page/%d/" to "Adventure",
        "animation/page/%d/" to "Animation",
        "comedy/page/%d/" to "Comedy",
        "crime/page/%d/" to "Crime",
        "drama/page/%d/" to "Drama",
        "fantasy/page/%d/" to "Fantasy",
        "horror/page/%d/" to "Horror",
        "mystery/page/%d/" to "Mystery",
        "romance/page/%d/" to "Romance",
        "science-fiction/page/%d/" to "Sci-Fi",
        "thriller/page/%d/" to "Thriller",
        "country/korea/page/%d/" to "Korea",
        "country/japan/page/%d/" to "Japan"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val path = request.data.format(page)
        val document = app.get(fixUrl(path)).document
        val items = document.select("article.item, article.item-infinite, article")
            .mapNotNull { it.toSearchResult() }
        return newHomePageResponse(request.name, items.distinctBy { it.url })
    }

    // Some DutaMovie21 cards prepend the WordPress accessibility label
    // "Permalink ke:" to the anchor text. Remove it before exposing titles.
    private fun cleanTitle(value: String): String = value
        .replace(Regex("(?i)^\\s*permalink\\s+ke\\s*:\\s*"), "")
        .trim()

    private fun normalizeCategory(value: String): String =
        value.lowercase().replace(Regex("\\s+"), " ").trim().trimEnd(':')

    private fun isBlockedCategory(label: String, href: String = ""): Boolean {
        val normalizedLabel = normalizeCategory(label)
        val normalizedUrl = href.substringBefore("?").substringBefore("#").trimEnd('/')
        val slug = normalizedUrl.substringAfterLast('/').lowercase().replace('-', ' ')
        val isTaxonomyUrl = listOf("/genre/", "/quality/", "/tag/", "/category/", "/blog-category/")
            .any { normalizedUrl.contains(it) }

        return normalizedLabel in blockedCategoryNames ||
            (isTaxonomyUrl && slug in blockedCategoryNames) ||
            (normalizedUrl.contains("/quality/") && slug in setOf("17", "18"))
    }

    // Filter using exact quality/category labels, not title or synopsis text.
    // This avoids removing ordinary films merely because a description mentions
    // LGBTQ topics or contains one of the blocked words.
    private fun Element.hasBlockedCategory(): Boolean {
        val categoryLinks = select(
            "div.gmr-moviedata a, .genre a, a[href*='/genre/'], " +
                "a[href*='/quality/'], a[href*='/tag/'], a[rel=tag], " +
                "a[href*='/category/'], a[href*='/blog-category/']"
        )
        if (categoryLinks.any { isBlockedCategory(it.text(), it.attr("href")) }) return true

        return select(".gmr-quality-item, .gmr-qual, .quality")
            .any { isBlockedCategory(it.text()) }
    }

    private fun Element.toSearchResult(): SearchResponse? {
        if (hasBlockedCategory()) return null

        val titleElement = selectFirst("h2.entry-title a, h3 a, a[title]")
        val title = cleanTitle(
            titleElement?.attr("title")?.trim()?.takeIf { it.isNotBlank() }
                ?: titleElement?.text()?.trim().orEmpty().ifBlank {
                    selectFirst("h2.entry-title, h3, .entry-title")?.text().orEmpty()
                }
        ).ifBlank { return null }
        val href = fixUrlNull(titleElement?.attr("href") ?: selectFirst("a[href]")?.attr("href")) ?: return null
        val posterElement = selectFirst("a img, img")
        val poster = fixUrlNull(
            posterElement?.let {
                it.attr("data-src").ifBlank {
                    it.attr("data-lazy-src").ifBlank {
                        it.attr("data-original").ifBlank {
                            it.attr("src").ifBlank { it.attr("srcset").substringBefore(" ") }
                        }
                    }
                }
            }
        )
        val quality = select("div.gmr-qual, div.gmr-quality-item > a, .quality")
            .text().trim().replace("-", "")
        val rating = selectFirst("div.gmr-rating-item")?.ownText()?.trim()?.toDoubleOrNull()
        val isSeries = href.contains("/tv/") ||
            selectFirst(".gmr-numbeps, .episode, .episodes") != null ||
            title.contains(Regex("(?i)\\b(season|episode|series|tv)\\b"))

        // Missing quality metadata does not make a title a TV series.
        // Determine the type from its URL, episode metadata, or title instead.
        return if (isSeries) {
            newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
                posterUrl = poster
            }
        } else {
            newMovieSearchResponse(title, href, TvType.Movie) {
                posterUrl = poster
                if (quality.isNotBlank()) addQuality(quality)
                rating?.let { score = Score.from10(it) }
            }
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        // This site's search endpoint filters WordPress posts and TV entries explicitly.
        val searchUrl = "$mainUrl/?s=$encoded&post_type%5B%5D=post&post_type%5B%5D=tv"
        val document = app.get(searchUrl).document
        return document.select("article.item-infinite, article.item")
            .mapNotNull { it.toSearchResult() }
            .distinctBy { it.url }
    }

    override suspend fun load(url: String): LoadResponse {
        val response = app.get(url)
        val document = response.document

        val title = cleanTitle(
            document.selectFirst("h1.entry-title, h1")?.text().orEmpty()
        )
        val poster = fixUrlNull(
            document.selectFirst("figure.pull-left img, .poster img, .content-thumbnail img, meta[property=og:image]")?.let {
                if (it.tagName() == "meta") it.attr("content") else
                    it.attr("data-src").ifBlank {
                        it.attr("data-lazy-src").ifBlank {
                            it.attr("data-original").ifBlank { it.attr("src") }
                        }
                    }
            }
        )
        val tags = document.select(
            "div.gmr-moviedata a, .genre a, a[href*='/genre/'], a[href*='/tag/']"
        ).mapNotNull { tag ->
            val label = tag.text().trim()
            label.takeIf { it.isNotBlank() && !isBlockedCategory(it, tag.attr("href")) }
        }.distinct()
        val year = document.select("div.gmr-moviedata strong:contains(Year:) a, .year, [itemprop=datePublished]")
            .firstOrNull()?.text()?.trim()?.take(4)?.toIntOrNull()
        val tvType = if (
            url.contains("/tv/") ||
            document.select("div.vid-episodes a, div.gmr-listseries a, .episodes a").isNotEmpty()
        ) TvType.TvSeries else TvType.Movie
        val description = document.selectFirst("div[itemprop=description], .entry-content .description, .synopsis")?.text()?.trim()
            ?: document.selectFirst("meta[property=og:description]")?.attr("content")
        val trailer = document.selectFirst("a.gmr-trailer-popup, a[href*='youtube.com/watch']")?.attr("href")
        val rating = document.selectFirst("div.gmr-meta-rating span[itemprop=ratingValue], [itemprop=ratingValue]")?.text()?.trim()
        val actors = document.select("span[itemprop=actors] a, .actor a")
            .map { it.text().trim() }.filter { it.isNotBlank() }
        val duration = document.selectFirst("span[property=duration], .duration")
            ?.text()?.replace(Regex("\\D"), "")?.toIntOrNull()
        val recommendations = document.select("article.item, article.item-infinite")
            .mapNotNull { it.toSearchResult() }
            .filterNot { it.url == url }

        return if (tvType == TvType.TvSeries) {
            val episodes = document.select("div.vid-episodes a, div.gmr-listseries a, .episodes a").mapNotNull { episodeElement ->
                val href = fixUrlNull(episodeElement.attr("href")) ?: return@mapNotNull null
                val rawTitle = episodeElement.attr("title").ifBlank { episodeElement.text() }.trim()
                val number = Regex("(?i)(?:episode|eps?)\\s*(\\d+)")
                    .find(rawTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
                newEpisode(href) {
                    name = rawTitle.ifBlank { number?.let { "Episode $it" } ?: "Episode" }
                    this.episode = number
                    posterUrl = poster
                }
            }

            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                posterUrl = poster
                this.year = year
                plot = description
                this.tags = tags
                addScore(rating)
                addActors(actors)
                this.recommendations = recommendations
                this.duration = duration ?: 0
                addTrailer(trailer)
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                posterUrl = poster
                this.year = year
                plot = description
                this.tags = tags
                addScore(rating)
                addActors(actors)
                this.recommendations = recommendations
                this.duration = duration ?: 0
                addTrailer(trailer)
            }
        }
    }

    private fun normalizeAbyssPlayerUrl(input: String): String {
        return runCatching {
            val uri = URI(input)
            val host = uri.host?.lowercase().orEmpty()
            val supportedHosts = listOf(
                "abyssplayer.com", "abysscdn.com", "short.icu",
                "embedplayabyss.top", "playhydrax.com", "abyss.to"
            )
            if (supportedHosts.none { host == it || host.endsWith(".$it") }) return input

            val queryId = uri.rawQuery.orEmpty().split("&")
                .firstOrNull { it.startsWith("v=") }
                ?.substringAfter("=")
            val id = queryId?.takeIf { it.matches(Regex("[\\w-]+")) }
                ?: uri.path.trim('/').substringAfterLast('/')
                    .takeIf { it.matches(Regex("[\\w-]+")) }
                ?: return input

            val playerHost = if (host.endsWith(".abyssplayer.com")) host else "player.abyssplayer.com"
            "https://$playerHost/?v=$id"
        }.getOrDefault(input)
    }

    private fun resolveAbyssUrl(base: String, value: String): String? {
        if (value.isBlank()) return null
        return runCatching {
            val target = URI(value.trim())
            if (target.isAbsolute) target.toString() else URI(base).resolve(target).toString()
        }.getOrNull()
    }

    // AbyssPlayer stores its media configuration in a base64 JSON object.
    // Newer player versions encrypt the media JSON with AES-CTR and expose
    // separate audio files alongside the video HLS playlist.
    private suspend fun loadAbyssPlayer(
        url: String,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val playerUrl = normalizeAbyssPlayerUrl(url)
        val pageHeaders = mapOf(
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
        )
        val response = app.get(playerUrl, referer = playerUrl, headers = pageHeaders)
        val html = response.text
        val encoded = Regex("""(?:const|var)\s+datas\s*=\s*"([^"]+)"""")
            .find(html)?.groupValues?.getOrNull(1) ?: return false
        val datasBytes = runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull() ?: return false
        val datas = runCatching {
            JsonParser.parseString(String(datasBytes, Charsets.ISO_8859_1)).asJsonObject
        }.getOrNull() ?: return false

        val rawMedia = datas.get("media") ?: return false
        val media = if (rawMedia.isJsonObject) {
            rawMedia.asJsonObject
        } else {
            val encrypted = rawMedia.asString
            val userId = datas.get("user_id")?.asString ?: return false
            val slug = datas.get("slug")?.asString ?: return false
            val md5Id = datas.get("md5_id")?.asString ?: return false
            val seed = "$userId:$slug:$md5Id"
            val firstDot = seed.indexOf('.')
            val cleaned = (if (firstDot == -1) seed else seed.removeRange(firstDot, firstDot + 1))
                .replace(":", "").replace("-", "")
            val keySource = if (cleaned.isNotEmpty() && cleaned.all { it.isDigit() }) {
                ByteArray(seed.length) { index ->
                    val char = seed[index]
                    if (char.isDigit()) char.digitToInt().toByte() else char.code.toByte()
                }
            } else seed.toByteArray(Charsets.UTF_8)
            val key = MessageDigest.getInstance("MD5").digest(keySource)
                .joinToString("") { "%02x".format(it) }.toByteArray(Charsets.US_ASCII)
            val encryptedBytes = encrypted.toByteArray(Charsets.ISO_8859_1)
            val decrypted = runCatching {
                Cipher.getInstance("AES/CTR/NoPadding").run {
                    init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key.copyOfRange(0, 16)))
                    doFinal(encryptedBytes)
                }
            }.getOrNull() ?: return false
            runCatching { JsonParser.parseString(String(decrypted, Charsets.UTF_8)).asJsonObject }
                .getOrNull() ?: return false
        }

        val hls = media.getAsJsonObject("hls")
        val playerOrigin = runCatching {
            val uri = URI(playerUrl)
            "${uri.scheme}://${uri.host}"
        }.getOrDefault("https://player.abyssplayer.com")
        val playerHeaders = mapOf("Referer" to playerUrl, "Origin" to playerOrigin)
        val audioTracks = hls?.getAsJsonArray("sources")?.mapNotNull { item ->
            val source = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val language = source.get("language")?.takeIf { !it.isJsonNull }?.asString
            if (language.isNullOrBlank()) return@mapNotNull null
            val rawAudio = source.get("url")?.takeIf { !it.isJsonNull }?.asString
                ?: source.get("file")?.takeIf { !it.isJsonNull }?.asString
                ?: return@mapNotNull null
            val audioUrl = resolveAbyssUrl(playerUrl, rawAudio) ?: return@mapNotNull null
            newAudioFile(audioUrl) { headers = playerHeaders }
        }.orEmpty()

        val videoUrls = linkedSetOf<String>()
        listOf("file", "url").forEach { key ->
            hls?.get(key)?.takeIf { !it.isJsonNull }?.asString?.let { videoUrls.add(it) }
        }
        hls?.getAsJsonArray("sources")?.forEach { item ->
            val source = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val language = source.get("language")?.takeIf { !it.isJsonNull }?.asString
            if (!language.isNullOrBlank()) return@forEach
            val rawVideo = source.get("file")?.takeIf { !it.isJsonNull }?.asString
                ?: source.get("url")?.takeIf { !it.isJsonNull }?.asString
                ?: return@forEach
            if (rawVideo.contains(".m3u8", ignoreCase = true)) videoUrls.add(rawVideo)
        }

        val playableSources = mutableListOf<Pair<String, ExtractorLinkType>>()
        videoUrls.forEach { rawVideo ->
            val videoUrl = resolveAbyssUrl(playerUrl, rawVideo) ?: return@forEach
            playableSources.add(videoUrl to ExtractorLinkType.M3U8)
        }

        // Some AbyssPlayer configurations expose MP4 files instead of HLS.
        // Keep these available as a fallback rather than returning no links.
        media.getAsJsonObject("mp4")?.getAsJsonArray("sources")?.forEach { item ->
            val source = item.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val rawFile = source.get("file")?.takeIf { !it.isJsonNull }?.asString
            val fileUrl = rawFile?.let { resolveAbyssUrl(playerUrl, it) }?.let { resolved ->
                if (resolved.contains("?")) "$resolved&ext=.mp4" else "$resolved?ext=.mp4"
            }
            val directUrl = if (fileUrl == null) {
                val base = source.get("url")?.takeIf { !it.isJsonNull }?.asString
                val path = source.get("path")?.takeIf { !it.isJsonNull }?.asString
                if (base.isNullOrBlank() || path.isNullOrBlank() || base.contains("sssrr.org")) {
                    null
                } else {
                    resolveAbyssUrl(playerUrl, base.trimEnd('/') + "/" + path.trimStart('/'))
                }
            } else null
            (fileUrl ?: directUrl)?.let { playableSources.add(it to ExtractorLinkType.VIDEO) }
        }

        var emitted = false
        playableSources.distinctBy { it.first }.forEach { (videoUrl, linkType) ->
            @Suppress("DEPRECATION")
            val link = ExtractorLink(
                source = name,
                name = "AbyssPlayer",
                url = videoUrl,
                referer = playerUrl,
                quality = Qualities.Unknown.value,
                type = linkType,
                headers = playerHeaders,
                audioTracks = audioTracks
            )
            callback(link)
            emitted = true
        }
        return emitted
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = try {
            app.get(data).document
        } catch (_: Exception) {
            return false
        }

        val seenPages = mutableSetOf(data)
        val seenEmbeds = mutableSetOf<String>()
        var found = false

        // Only mark the link as found after an extractor actually emits it.
        val safeCallback: (ExtractorLink) -> Unit = { link ->
            found = true
            callback(link)
        }

        suspend fun loadEmbed(rawUrl: String, referer: String) {
            val embed = fixUrlNull(rawUrl.trim()) ?: return
            if (embed.isBlank() || embed.startsWith("javascript:") || !seenEmbeds.add(embed)) return

            val isAbyss = listOf(
                "abyssplayer.com", "abysscdn.com", "short.icu",
                "embedplayabyss.top", "playhydrax.com", "abyss.to"
            ).any { embed.contains(it, ignoreCase = true) }

            val abyssLoaded = if (isAbyss) {
                runCatching {
                    loadAbyssPlayer(embed, subtitleCallback, safeCallback)
                }.getOrDefault(false)
            } else {
                false
            }

            if (!abyssLoaded) {
                runCatching {
                    loadExtractor(embed, referer, subtitleCallback, safeCallback)
                }
            }
        }

        suspend fun loadPlayerPage(pageUrl: String) {
            if (pageUrl.isBlank() || !seenPages.add(pageUrl)) return
            val playerDocument = try {
                app.get(pageUrl, referer = data).document
            } catch (_: Exception) {
                return
            }

            playerDocument.select(
                "iframe[src], iframe[data-src], iframe[data-litespeed-src], iframe[data-lazy-src]"
            ).forEach { iframe ->
                val iframeUrl = iframe.attr("data-litespeed-src")
                    .ifBlank { iframe.attr("data-src") }
                    .ifBlank { iframe.attr("data-lazy-src") }
                    .ifBlank { iframe.attr("src") }
                if (iframeUrl.isNotBlank()) loadEmbed(iframeUrl, pageUrl)
            }
        }

        // Collect the currently selected player and every visible Server 1/2/3/4
        // page. DutaMovie21 changes the iframe through a ?player=N page parameter,
        // so parsing only the first iframe misses the other available servers.
        val serverPattern = Regex("(?i)server\\s*\\d+")
        val serverPages = document.select("a[href]")
            .filter { serverPattern.containsMatchIn(it.text().trim()) }
            .mapNotNull { fixUrlNull(it.attr("href")) }
            .distinct()

        serverPages.forEach { loadPlayerPage(it) }

        // Also support the site's older Muvipro player-tab markup.
        val tabPages = document.select(
            "ul.muvipro-player-tabs li a, .player-list a, .play-video a"
        ).mapNotNull { fixUrlNull(it.attr("href")) }.distinct()
        tabPages.forEach { loadPlayerPage(it) }

        // Always inspect iframes already present on the title page (active server).
        document.select(
            "iframe[src], iframe[data-src], iframe[data-litespeed-src], iframe[data-lazy-src]"
        ).forEach { iframe ->
            val iframeUrl = iframe.attr("data-litespeed-src")
                .ifBlank { iframe.attr("data-src") }
                .ifBlank { iframe.attr("data-lazy-src") }
                .ifBlank { iframe.attr("src") }
            if (iframeUrl.isNotBlank()) loadEmbed(iframeUrl, data)
        }

        // Some versions expose player URLs through AJAX tabs instead of iframes.
        document.select("div.tab-content-ajax iframe, div.gmr-embed-responsive iframe")
            .forEach { iframe ->
                val iframeUrl = iframe.attr("data-litespeed-src")
                    .ifBlank { iframe.attr("data-src") }
                    .ifBlank { iframe.attr("src") }
                if (iframeUrl.isNotBlank()) loadEmbed(iframeUrl, data)
            }

        // Keep download mirrors as optional fallbacks, without treating arbitrary
        // page links as video sources.
        document.select("ul.gmr-download-list li a, .download a, a[href]")
            .filter {
                val label = it.text().trim()
                label.contains("link download", ignoreCase = true) ||
                    label.matches(Regex("(?i)download\\s*\\d+"))
            }
            .mapNotNull { fixUrlNull(it.attr("href")) }
            .distinct()
            .forEach { downloadUrl ->
                if (seenEmbeds.add(downloadUrl)) {
                    runCatching {
                        loadExtractor(downloadUrl, data, subtitleCallback, safeCallback)
                    }
                }
            }

        return found
    }
}
