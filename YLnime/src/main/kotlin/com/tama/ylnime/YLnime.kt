package com.tama.ylnime

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.json.JSONArray
import org.jsoup.nodes.Element

class YLnime : MainAPI() {
    override var mainUrl = "https://ylnime.com"
    override var name = "YLnime"
    override var lang = "id"
    override val hasMainPage = true
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.Anime, TvType.TvSeries, TvType.AnimeMovie)

    override val mainPage = mainPageOf(
        "$mainUrl/baru.php" to "Baru Rilis",
        "$mainUrl/ongoing.php" to "Sedang Tayang",
        "$mainUrl/completed.php" to "Tamat",
        "$mainUrl/movies.php" to "Anime Movie",
        "$mainUrl/anime-list.php" to "Daftar Anime A-Z"
    )

    private fun pageUrl(value: String): String {
        val v = value.trim()
        return when {
            v.startsWith("http://") || v.startsWith("https://") -> v
            v.startsWith("/?") -> "$mainUrl/index.php?${v.removePrefix("/?")}"
            v.startsWith("?") -> "$mainUrl/index.php$v"
            v.startsWith("/") -> "$mainUrl$v"
            else -> "$mainUrl/$v"
        }
    }

    private fun Element.toAnime(): SearchResponse? {
        val anchor = selectFirst("a[href*='series=']") ?: return null
        val href = pageUrl(anchor.attr("href"))
        val title = (selectFirst(".card-title")?.text()
            ?: selectFirst("h5, h6")?.text()
            ?: anchor.attr("title").ifBlank { anchor.text() })
            .replace("Nonton Anime", "", ignoreCase = true)
            .replace("Sub Indo", "", ignoreCase = true)
            .trim()
        if (title.isBlank()) return null
        val image = selectFirst("img")?.let {
            it.attr("src").ifBlank { it.attr("data-src").ifBlank { it.attr("data-lazy-src") } }
        }?.takeIf { it.isNotBlank() && !it.contains("placeholder", true) }?.let { fixUrl(it) }
        val movie = href.contains("movie", true) || selectFirst("small")?.text()?.contains("movie", true) == true
        return newAnimeSearchResponse(title, href, if (movie) TvType.AnimeMovie else TvType.Anime) {
            posterUrl = image
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val target = if (page <= 1) request.data else {
            if (request.data.contains("?")) "${request.data}&page=$page"
            else "${request.data}?page=$page"
        }
        val doc = app.get(target, referer = "$mainUrl/").document
        val results = doc.select("div.card, div.col-6, div.col-md-3, div.col-lg-2")
            .mapNotNull { it.toAnime() }
            .distinctBy { it.url }
        return newHomePageResponse(request.name, results, hasNext = results.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val encoded = query.trim().replace(" ", "+")
        val doc = app.get("$mainUrl/index.php?search=$encoded", referer = "$mainUrl/").document
        return doc.select("div.card, div.col-6, div.col-md-3, div.col-lg-2")
            .mapNotNull { it.toAnime() }
            .distinctBy { it.url }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse {
        val fixed = pageUrl(url)
        val doc = app.get(fixed, referer = "$mainUrl/").document
        val rawTitle = doc.selectFirst("h1")?.text()
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")
            ?: throw ErrorLoadingException("Judul anime tidak ditemukan")
        val title = rawTitle.replace(Regex("(?i)nonton anime|nonton|sub indo hd|sub indo"), "").trim()
        val poster = (doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?: doc.selectFirst("img.card-img-top, .series-poster img")?.let {
                it.attr("src").ifBlank { it.attr("data-src") }
            })?.let { fixUrl(it) }
        val synopsis = doc.select("div.synopsis, p.synopsis, div.description, div.content, div.card-body p")
            .text().trim().ifBlank { null }
        val genres = doc.select("div.genres a, span.badge")
            .map { it.text().trim() }.filter { it.length > 1 && !it.contains("episode", true) }
        val episodeList = doc.select("a[href*='episode=']").mapNotNull { a ->
            val href = a.attr("href").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val label = a.text().trim()
            val number = Regex("(?i)episode\\s*(\\d+)").find(label)?.groupValues?.get(1)?.toIntOrNull()
            newEpisode(pageUrl(href)) {
                name = label.ifBlank { "Episode ${number ?: ""}" }
                episode = number
            }
        }.distinctBy { it.data }.sortedBy { it.episode ?: 0 }

        val movie = fixed.contains("movie", true) || doc.select("small").text().contains("movie", true)
        if (movie && episodeList.size <= 1) {
            return newMovieLoadResponse(title, fixed, TvType.AnimeMovie, episodeList.firstOrNull()?.data ?: fixed) {
                posterUrl = poster
                plot = synopsis
                tags = genres
            }
        }
        return newTvSeriesLoadResponse(title, fixed, TvType.Anime, episodeList) {
            posterUrl = poster
            plot = synopsis
            tags = genres
            showStatus = if (doc.text().contains("Ongoing", true) || doc.text().contains("Sedang Tayang", true))
                ShowStatus.Ongoing else ShowStatus.Completed
        }
    }

    private suspend fun parseStreams(html: String, referer: String): List<ExtractorLink> {
        val found = mutableListOf<ExtractorLink>()
        val match = Regex("""const\s+streams\s*=\s*(\[[\s\S]*?\]);""").find(html) ?: return found
        try {
            val array = JSONArray(match.groupValues[1])
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val raw = item.optString("link").replace("\\/", "/")
                if (raw.isBlank()) continue
                val resolution = item.optString("reso", raw)
                val quality = when {
                    resolution.contains("1080") || raw.contains("1080") -> Qualities.P1080.value
                    resolution.contains("720") || raw.contains("720") -> Qualities.P720.value
                    resolution.contains("480") || raw.contains("480") -> Qualities.P480.value
                    resolution.contains("360") || raw.contains("360") -> Qualities.P360.value
                    else -> Qualities.Unknown.value
                }
                val host = when {
                    raw.contains("pixeldrain", true) -> "Pixeldrain"
                    raw.contains("animekita", true) -> "YLnime CDN"
                    raw.contains("blogger", true) || raw.contains("googlevideo", true) -> "Blogger"
                    else -> "YLnime"
                }
                if (raw.contains(".m3u8", true)) {
                    M3u8Helper.generateM3u8(host, raw, referer).forEach { found.add(it) }
                } else {
                    found.add(newExtractorLink(host, host, raw, type = INFER_TYPE) {
                        this.referer = "$mainUrl/"
                        this.quality = quality
                    })
                }
            }
        } catch (_: Exception) { }
        return found
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val target = pageUrl(data)
        val doc = app.get(target, referer = "$mainUrl/").document
        val links = parseStreams(doc.html(), target).toMutableList()
        doc.select("iframe[src]").forEach { frame ->
            val src = fixUrlNull(frame.attr("src")) ?: return@forEach
            if (!src.contains("ads", true)) {
                loadExtractor(src, target, subtitleCallback) { links.add(it) }
            }
        }
        links.distinctBy { it.url }.sortedByDescending { it.quality }.forEach(callback)
        return links.isNotEmpty()
    }
}
