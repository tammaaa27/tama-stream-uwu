package com.hexated

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.httpsify
import com.lagradost.cloudstream3.utils.loadExtractor
import org.jsoup.nodes.Element
import java.net.URI

open class Gomov : MainAPI() {
    override var mainUrl = "https://new3.pusatfilm21info.com"
    private var directUrl: String? = null
    override var name = "Pusat Film"
    override val hasMainPage = true
    override var lang = "id"
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries, TvType.AsianDrama)
    override val mainPage = mainPageOf(
        "movie?sort=latest" to "Film Terbaru",
        "series?sort=release" to "Serial TV Terbaru"
    )

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val path = request.data
        val url = if (page <= 1) "$" + "mainUrl/$" + "path" else "$" + "mainUrl/" + path.substringBefore('?') + "/page/$" + "page/"
        val document = app.get(url).document
        val cards = document.select("article.item, article, .movie-item, .film-item, .poster, .item")
        return newHomePageResponse(request.name, cards.mapNotNull { it.toSearchResult() }.distinctBy { it.url })
    }

    private fun Element.toSearchResult(): SearchResponse? {
        val anchor = selectFirst("h2.entry-title a, .title a, h2 a, h3 a, a[href].poster, a[href]") ?: return null
        val href = fixUrl(anchor.attr("href"))
        if (href.isBlank() || href == mainUrl) return null
        val title = (selectFirst("h2.entry-title, .title, h2, h3")?.text()
            ?: anchor.attr("title").ifBlank { anchor.text() }).trim()
        if (title.isBlank()) return null
        val image = selectFirst("img")
        val poster = fixUrlNull(image?.let { it.attr("data-src").ifBlank { it.attr("data-lazy-src").ifBlank { it.attr("src") } } })
        val isSeries = href.contains("/series/") || href.contains("/tv/")
        return if (isSeries) newTvSeriesSearchResponse(title, href, TvType.TvSeries) {
            posterUrl = poster
        } else newMovieSearchResponse(title, href, TvType.Movie) {
            posterUrl = poster
        }
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val document = app.get("$" + "mainUrl/search?q=" + query.replace(" ", "+")).document
        return document.select("article.item, article, .movie-item, .film-item, .poster, .item")
            .mapNotNull { it.toSearchResult() }.distinctBy { it.url }
    }

    override suspend fun load(url: String): LoadResponse {
        val fetch = app.get(url)
        directUrl = getBaseUrl(fetch.url)
        val document = fetch.document
        val title = document.selectFirst("h1.entry-title, h1")?.text()?.trim() ?: throw Error("Title not found")
        val poster = fixUrlNull(document.selectFirst("meta[property=og:image]")?.attr("content")
            ?: document.selectFirst("figure img, .poster img, img")?.let { it.attr("data-src").ifBlank { it.attr("src") } })
        val description = document.selectFirst("meta[name=description]")?.attr("content")
            ?: document.selectFirst("[itemprop=description], .description, .plot")?.text()?.trim()
        val tags = document.select(".genres a, .genre a, a[href*='/genre/']").map { it.text() }.filter { it.isNotBlank() }
        val year = Regex("(19|20)\\d{2}").find(document.text())?.value?.toIntOrNull()
        val rating = document.selectFirst("[itemprop=ratingValue], .rating")?.text()?.trim()?.toDoubleOrNull()?.times(10)?.toInt()
        val isSeries = url.contains("/series/") || url.contains("/tv/") ||
            document.select("a[href*='episode'], a[href*='/season/']").isNotEmpty()
        val recommendations = document.select("article.item, .movie-item, .film-item").mapNotNull { it.toSearchResult() }
        return if (isSeries) {
            val episodes = document.select("div.vid-episodes a, div.gmr-listseries a, .episodes a, a[href*='episode']")
                .mapNotNull { ep ->
                    val href = fixUrl(ep.attr("href"))
                    val name = ep.attr("title").ifBlank { ep.text() }.trim()
                    val number = Regex("(?i)episode\\s*(\\d+)").find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex("(?i)e(\\d+)").find(name)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (href.isBlank() || number == null) null else Episode(href, name, episode = number)
                }.distinctBy { it.url }
            newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
                posterUrl = poster; plot = description; this.tags = tags; this.year = year; this.rating = rating
                addTrailer(document.selectFirst("a[href*='youtube'], a[href*='youtu.be']")?.attr("href"))
                this.recommendations = recommendations
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                posterUrl = poster; plot = description; this.tags = tags; this.year = year; this.rating = rating
                addTrailer(document.selectFirst("a[href*='youtube'], a[href*='youtu.be']")?.attr("href"))
                this.recommendations = recommendations
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document
        val id = document.selectFirst("div#muvipro_player_content_id")?.attr("data-id")
        if (!id.isNullOrEmpty()) {
            document.select("div.tab-content-ajax").apmap { tab ->
                val iframe = app.post(
                    (directUrl ?: mainUrl) + "/wp-admin/admin-ajax.php",
                    data = mapOf("action" to "muvipro_player_content", "tab" to tab.attr("id"), "post_id" to id)
                ).document.selectFirst("iframe")?.attr("src")
                if (!iframe.isNullOrBlank()) loadExtractor(httpsify(iframe), (directUrl ?: mainUrl) + "/", subtitleCallback, callback)
            }
        } else {
            document.select("iframe, .player-embed iframe").apmap { frame ->
                val src = frame.attr("data-src").ifBlank { frame.attr("src") }
                if (src.isNotBlank()) loadExtractor(httpsify(src), mainUrl + "/", subtitleCallback, callback)
            }
        }
        return true
    }

    private fun getBaseUrl(url: String): String = URI(url).let { it.scheme + "://" + it.host }
}
