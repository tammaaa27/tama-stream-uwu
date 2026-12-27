package com.sankanimeid

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import org.jsoup.nodes.Element
import java.net.URLEncoder

class SankanimeID : MainAPI() {
    override var mainUrl = "https://sankanime.web.id"
    override var name = "Sankanime ID"
    override var lang = "id"
    override val hasMainPage = true
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA)

    override val mainPage = mainPageOf(
        "$mainUrl/id" to "Anime Sub Indo",
        "$mainUrl/MOVIE" to "Movie Anime"
    )

    private val headers = mapOf(
        "User-Agent" to "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
        "Accept-Language" to "id-ID,id;q=0.9,en-US;q=0.8"
    )

    private fun Element.absoluteHref(): String? =
        attr("abs:href").ifBlank { attr("href") }.takeIf { it.isNotBlank() }

    private fun Element.toAnimeSearch(): SearchResponse? {
        val anchor = if (tagName() == "a") this else selectFirst("a[href]") ?: return null
        val href = anchor.absoluteHref() ?: return null
        val path = runCatching { java.net.URI(href).path.orEmpty() }.getOrDefault("")
        if (path.startsWith("/watch/") || path == "/id" || path.startsWith("/genre/") ||
            path.startsWith("/search") || path.startsWith("/sankalist/")) return null
        if (!Regex("/[^/]+-\\d+/?$").containsMatchIn(path)) return null

        val card = anchor.closest("article, .anime-card, .anime-item, .item, .film, li") ?: anchor
        val image = anchor.selectFirst("img") ?: card.selectFirst("img")
        val title = sequenceOf(
            anchor.attr("title").trim(),
            anchor.attr("aria-label").trim(),
            anchor.selectFirst("h2, h3, h4, .title, .name")?.text()?.trim().orEmpty(),
            card.selectFirst("h2, h3, h4, .title, .name")?.text()?.trim().orEmpty(),
            image?.attr("alt")?.trim().orEmpty(),
            anchor.text().trim(),
            card.text().trim().takeIf { it.length < 160 }.orEmpty()
        ).firstOrNull { it.isNotBlank() } ?: return null

        val poster = image?.let {
            it.attr("abs:data-src").ifBlank {
                it.attr("abs:data-lazy-src").ifBlank { it.attr("abs:src").ifBlank { it.attr("src") } }
            }
        }?.takeIf { it.isNotBlank() }

        return newAnimeSearchResponse(title, href, TvType.Anime) {
            posterUrl = poster
            addDubStatus(dubExist = false, subExist = true)
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val base = request.data
        val pageUrl = if (page <= 1) base else {
            if (base.contains("?")) "$base&page=$page" else "$base?page=$page"
        }
        val document = app.get(pageUrl, headers = headers).document
        val items = document.select("a[href], article, li, .anime-card, .anime-item")
            .mapNotNull { it.toAnimeSearch() }
            .distinctBy { it.url }
        val hasNext = document.selectFirst("a[rel=next], .pagination a.next, a.next") != null ||
            document.select("a[href]").any {
                it.text().trim().matches(Regex("(?i)(next|next page|berikutnya|›|»|>)"))
            }
        return newHomePageResponse(request.name, items, hasNext)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val document = app.get("$mainUrl/search?keyword=$encoded", headers = headers).document
        return document.select("a[href], article, li, .anime-card, .anime-item")
            .mapNotNull { it.toAnimeSearch() }
            .distinctBy { it.url }
    }

    override suspend fun load(url: String): LoadResponse {
        val document = app.get(url, headers = headers).document
        val title = document.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: document.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            ?: throw ErrorLoadingException("Anime title not found")

        val poster = document.selectFirst("meta[property=og:image]")?.attr("content")
            ?.takeIf { it.isNotBlank() }
            ?: document.selectFirst(".poster img, img.poster")?.let {
                it.attr("abs:src").ifBlank { it.attr("abs:data-src") }
            }?.takeIf { it.isNotBlank() }

        val bodyText = document.select("body").text().take(3500)
        val description = document.selectFirst("meta[name=description]")?.attr("content")
            ?.takeIf { it.isNotBlank() }
            ?: document.selectFirst(".synopsis, .description, .overview, .anime-description")?.text()?.trim()

        val watchLinks = document.select("a[href*=/watch/]").mapNotNull { a ->
            val href = a.absoluteHref() ?: return@mapNotNull null
            val label = a.text().trim().ifBlank { a.attr("title").trim() }
            href to label
        }.distinctBy { it.first }

        val episodes = watchLinks.mapIndexed { index, pair ->
            val href = pair.first
            val label = pair.second
            val number = Regex("(?i)(?:episode|ep\\.?|eps?)\\s*(\\d+)").find(label)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            newEpisode(href) {
                name = label.ifBlank { "Episode ${number ?: index + 1}" }
                episode = number ?: if (watchLinks.size == 1) 1 else index + 1
            }
        }.sortedBy { it.episode }

        val type = when {
            bodyText.contains("Movie", true) -> TvType.AnimeMovie
            bodyText.contains("OVA", true) -> TvType.OVA
            else -> TvType.Anime
        }
        val year = Regex("\\b(19|20)\\d{2}\\b").find(bodyText)?.value?.toIntOrNull()
        val genres = document.select("a[href*=/genre/]").map { it.text().trim() }
            .filter { it.isNotBlank() }.distinct()

        return newAnimeLoadResponse(title, url, type) {
            engName = title
            posterUrl = poster
            backgroundPosterUrl = poster
            plot = description
            this.year = year
            tags = genres
            showStatus = if (bodyText.contains("Ongoing", true) || bodyText.contains("Currently Airing", true)) {
                ShowStatus.Ongoing
            } else {
                ShowStatus.Completed
            }
            addEpisodes(DubStatus.Subbed, episodes)
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data, headers = headers, referer = "$mainUrl/").document
        val candidates = linkedSetOf<String>()

        document.select("video source[src], video[src], source[src], iframe[src], iframe[data-src]").forEach { el ->
            val raw = el.attr("abs:src").ifBlank {
                el.attr("abs:data-src").ifBlank { el.attr("src").ifBlank { el.attr("data-src") } }
            }
            if (raw.startsWith("http")) candidates.add(raw)
        }

        document.select("a[href]").forEach { a ->
            val href = a.absoluteHref() ?: return@forEach
            if (href.contains(".m3u8", true) || href.contains(".mp4", true)) candidates.add(href)
        }

        document.select("script").forEach { script ->
            val body = script.data() + script.html()
            Regex("""(?i)(https?:\\?/\\?/[^"'\\s<>]+(?:m3u8|mp4)(?:\\?[^"'\\s<>]*)?)""")
                .findAll(body).forEach { match ->
                    candidates.add(match.value.replace("\\/", "/").replace("&amp;", "&"))
                }
        }

        candidates.forEach { link ->
            loadExtractor(link, data, subtitleCallback, callback)
        }
        return candidates.isNotEmpty()
    }
}
