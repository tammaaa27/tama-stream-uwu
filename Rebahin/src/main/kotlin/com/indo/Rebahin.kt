package com.indo

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

class Rebahin : MainAPI() {
    override var mainUrl = "http://74.113.235.215"
    override var name = "Rebahin"
    override val hasMainPage = true
    override var lang = "id"
    override val hasDownloadSupport = true
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)

    override val mainPage = mainPageOf("$mainUrl/" to "Home")

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        // The upstream site has changed its homepage data format more than once.
        // Prefer the API when it returns usable data, then fall back to the HTML cards.
        val sections = mutableListOf<HomePageList>()
        listOf(
            "Movies" to "api/movies",
            "TV Series" to "api/tv"
        ).forEach { (label, path) ->
            getApiSection(label, page, path)?.let { sections.add(it) }
        }
        if (sections.isNotEmpty()) return newHomePageResponse(sections)

        val doc = app.get("$mainUrl/").document
        doc.select("section").forEach { section ->
            val heading = section.selectFirst("h2, h3")?.text()?.trim().orEmpty()
            if (heading.isBlank()) return@forEach
            val items = parseHtmlCards(section)
            if (items.isNotEmpty()) sections.add(HomePageList(heading, items))
        }
        if (sections.isEmpty()) {
            val items = parseHtmlCards(doc)
            if (items.isNotEmpty()) sections.add(HomePageList("Home", items))
        }
        return newHomePageResponse(sections)
    }

    private suspend fun getApiSection(label: String, page: Int, path: String): HomePageList? {
        return try {
            val response = app.get("$mainUrl/$path?page=$page&limit=24")
            val data = JSONObject(response.text).optJSONArray("data") ?: return null
            val items = (0 until data.length()).mapNotNull { index ->
                val item = data.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = item.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val type = item.optString("type", "movie")
                val posterPath = item.optString("posterPath")
                val poster = posterPath.takeIf { it.isNotBlank() }?.let {
                    if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it"
                }
                val score = item.optDouble("voteAverage", -1.0).takeIf { it >= 0.0 }
                val href = if (type == "tv") "/tv/$id" else "/movies/$id"
                if (type == "tv") newTvSeriesSearchResponse(title, fixUrl(href), TvType.TvSeries) {
                    posterUrl = poster
                    this.score = Score.from10(score)
                } else newMovieSearchResponse(title, fixUrl(href), TvType.Movie) {
                    posterUrl = poster
                    this.score = Score.from10(score)
                }
            }
            if (items.isEmpty()) null else HomePageList(label, items)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHtmlCards(root: org.jsoup.nodes.Element): List<SearchResponse> {
        return root.select("a[href^=/movies/], a[href^=/tv/]").mapNotNull { anchor ->
            val href = anchor.attr("href").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val image = anchor.selectFirst("img")
            val title = image?.attr("alt")?.trim()?.takeIf { it.isNotBlank() }
                ?: anchor.attr("title").trim().takeIf { it.isNotBlank() }
                ?: anchor.selectFirst("h3, h4")?.text()?.trim()?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            var poster = image?.let {
                it.attr("src").ifBlank { it.attr("data-src") }.ifBlank { it.attr("data-lazy-src") }
            }?.takeIf { it.isNotBlank() }
            if (poster?.startsWith("/_next/image") == true) {
                poster = Regex("[?&]url=([^&]+)").find(poster!!)?.groupValues?.getOrNull(1)?.let {
                    try { URLDecoder.decode(it, "UTF-8") } catch (_: Exception) { it }
                }
            }
            val rating = anchor.selectFirst("div.absolute.top-2.right-2")?.text()?.trim()?.toDoubleOrNull()
            if (href.startsWith("/tv/")) {
                newTvSeriesSearchResponse(title, fixUrl(href), TvType.TvSeries) {
                    posterUrl = poster
                    score = Score.from10(rating)
                }
            } else {
                newMovieSearchResponse(title, fixUrl(href), TvType.Movie) {
                    posterUrl = poster
                    score = Score.from10(rating)
                }
            }
        }.distinctBy { it.url }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        // Search API used by the upstream provider.
        try {
            val response = app.get("$mainUrl/api/search?q=$encoded")
            val data = JSONObject(response.text).optJSONArray("data")
            if (data != null) {
                val results = (0 until data.length()).mapNotNull { index ->
                    val item = data.optJSONObject(index) ?: return@mapNotNull null
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val title = item.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val type = item.optString("type", "movie")
                    val posterPath = item.optString("posterPath")
                    val poster = posterPath.takeIf { it.isNotBlank() }?.let {
                        if (it.startsWith("http")) it else "https://image.tmdb.org/t/p/w500$it"
                    }
                    val score = item.optDouble("voteAverage", -1.0).takeIf { it >= 0.0 }
                    val href = if (type == "tv") "/tv/$id" else "/movies/$id"
                    if (type == "tv") newTvSeriesSearchResponse(title, fixUrl(href), TvType.TvSeries) {
                        posterUrl = poster
                        this.score = Score.from10(score)
                    } else newMovieSearchResponse(title, fixUrl(href), TvType.Movie) {
                        posterUrl = poster
                        this.score = Score.from10(score)
                    }
                }
                if (results.isNotEmpty()) return results
            }
        } catch (_: Exception) {
            // Try the site's HTML search page below.
        }

        val searchUrls = listOf(
            "$mainUrl/search?q=$encoded",
            "$mainUrl/search?query=$encoded",
            "$mainUrl/?s=$encoded"
        )
        for (searchUrl in searchUrls) {
            try {
                val results = parseHtmlCards(app.get(searchUrl).document)
                if (results.isNotEmpty()) return results
            } catch (_: Exception) {
                // Continue to the next known search URL pattern.
            }
        }
        return emptyList()
    }

    override suspend fun load(url: String): LoadResponse {
        val response = app.get(url)
        val doc = response.document
        val html = response.text
        val title = doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("h1")?.text()?.trim()
            ?: throw ErrorLoadingException("Title not found")
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content")?.ifBlank { null }
        val description = doc.selectFirst("meta[property=og:description]")?.attr("content")?.ifBlank { null }
        val year = Regex("\\b20\\d{2}\\b").find(html)?.value?.toIntOrNull()
        val tags = doc.select("a[href*=genre], a[href*=category]").map { it.text() }.filter { it.isNotBlank() }
        val voteAvg = Regex("\"voteAverage\":([0-9.]+)").find(html)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val score = Score.from10(voteAvg)

        return if (url.contains("/tv/")) {
            val episodes = mutableListOf<Episode>()
            doc.select("a[href*=/episode-]").forEach { anchor ->
                val href = anchor.attr("href").ifBlank { return@forEach }
                val episodeNumber = Regex("episode-(\\d+)").find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val seasonNumber = Regex("season-(\\d+)").find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (episodeNumber != null) episodes.add(newEpisode(fixUrl(href)) {
                    name = anchor.text().ifBlank { "Episode $episodeNumber" }
                    episode = episodeNumber
                    season = seasonNumber ?: 1
                })
            }
            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes.distinctBy { it.data }) {
                posterUrl = poster
                plot = description
                this.tags = tags
                this.year = year
                this.score = score
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                posterUrl = poster
                plot = description
                this.tags = tags
                this.year = year
                this.score = score
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val html = app.get(data).text
        val normalized = (app.get(data).text ?: return true).replace("\\\"", "\"")
        val sourcePattern = Regex("\"(?:playbackUrl|url|file)\":\"([^\"]+)\"")
        sourcePattern.findAll(normalized).forEach { match ->
            val videoUrl = match.groupValues[1].replace("\\/", "/")
            if (videoUrl.startsWith("http")) {
                callback(newExtractorLink("Rebahin", "Rebahin", videoUrl) {
                    referer = "$mainUrl/"
                })
            }
        }
        return true
    }

    private fun fixUrl(url: String): String =
        if (url.startsWith("http")) url else "$mainUrl${if (url.startsWith("/")) "" else "/"}$url"
}
