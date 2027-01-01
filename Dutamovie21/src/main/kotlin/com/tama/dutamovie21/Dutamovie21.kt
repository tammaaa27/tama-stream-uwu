package com.tama.dutamovie21

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.LoadResponse.Companion.addActors
import com.lagradost.cloudstream3.LoadResponse.Companion.addScore
import com.lagradost.cloudstream3.LoadResponse.Companion.addTrailer
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element
import java.net.URLEncoder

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
        "country/indonesia/page/%d/" to "Indonesia",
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
        "country/china/page/%d/" to "China",
        "country/korea/page/%d/" to "Korea",
        "country/philippines/page/%d/" to "Philippines",
        "country/thailand/page/%d/" to "Thailand"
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

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document
        val seenEmbeds = mutableSetOf<String>()
        var found = false

        // Report success only when an extractor actually returns a playable link.
        val extractorCallback: (ExtractorLink) -> Unit = { link ->
            found = true
            callback(link)
        }

        document.select(
            "ul.muvipro-player-tabs li a, .player-list a, .play-video a, " +
                ".tab-content-ajax iframe, iframe[src]"
        ).forEach { element ->
            val raw = when {
                element.hasAttr("data-url") -> element.attr("data-url")
                element.hasAttr("href") -> element.attr("href")
                else -> element.attr("data-src").ifBlank { element.attr("src") }
            }
            val embed = fixUrlNull(raw) ?: return@forEach
            if (embed.startsWith("javascript:") || embed == data) return@forEach

            try {
                val iframe = if (element.tagName() == "a") {
                    app.get(embed, referer = data).document.selectFirst("iframe")?.let {
                        it.attr("data-litespeed-src").ifBlank {
                            it.attr("data-src").ifBlank { it.attr("src") }
                        }
                    }?.let { fixUrl(it) } ?: embed
                } else embed

                if (iframe.isBlank() || !seenEmbeds.add(iframe)) return@forEach
                loadExtractor(iframe, data, subtitleCallback, extractorCallback)
            } catch (_: Exception) {
                // Continue trying the other available player tabs.
            }
        }

        document.select("ul.gmr-download-list li a, .download a").forEach { link ->
            val downloadUrl = link.attr("href")
            if (downloadUrl.startsWith("http") && seenEmbeds.add(downloadUrl)) {
                try {
                    loadExtractor(downloadUrl, data, subtitleCallback, extractorCallback)
                } catch (_: Exception) {
                    // A broken download mirror must not prevent other links from loading.
                }
            }
        }
        return found
    }
}
