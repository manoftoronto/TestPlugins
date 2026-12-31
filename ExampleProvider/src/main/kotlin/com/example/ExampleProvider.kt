package com.example

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.nodes.Element

class FreePornGGProvider : MainAPI() {
    override var mainUrl = "https://www.freeporn.gg"
    override var name = "FreePornGG"
    override val hasMainPage = true
    override var lang = "en"
    override val supportedTypes = setOf(TvType.NSFW)

    override val mainPage = mainPageOf(
        "$mainUrl/latest-updates/" to "Latest Updates",
        "$mainUrl/most-popular/" to "Most Popular",
        "$mainUrl/top-rated/" to "Top Rated"
    )

    private fun Element.toSearchResult(): SearchResponse? {
        val anchor = this.selectFirst("a[href*=/videos/]") ?: this.selectFirst("a") ?: return null
        val href = fixUrl(anchor.attr("href"))
        val title = anchor.attr("title").ifBlank {
            this.selectFirst("strong.title, div.title, .title, h2, h3")?.text()?.trim() ?: ""
        }
        if (title.isBlank()) return null

        val img = this.selectFirst("img")
        val posterUrl = fixUrlNull(
            img?.attr("data-original")?.ifBlank { null }
                ?: img?.attr("data-webp")?.ifBlank { null }
                ?: img?.attr("data-src")?.ifBlank { null }
                ?: img?.attr("src")
        )

        return newMovieSearchResponse(title, href, TvType.NSFW) {
            this.posterUrl = posterUrl
        }
    }

    override suspend fun getMainPage(
        page: Int,
        request: MainPageRequest
    ): HomePageResponse {
        val url = if (page == 1) request.data else "${request.data}$page/"
        val document = app.get(url).document
        val home = document.select("div.list-videos div.item, div.item, article.item")
            .mapNotNull { it.toSearchResult() }
            .distinctBy { it.url }

        return newHomePageResponse(
            list = HomePageList(
                name = request.name,
                list = home,
                isHorizontalImages = true
            ),
            hasNext = home.isNotEmpty()
        )
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val formattedQuery = query.trim().replace(" ", "-")
        val document = app.get("$mainUrl/search/$formattedQuery/").document
        return document.select("div.list-videos div.item, div.item, article.item")
            .mapNotNull { it.toSearchResult() }
            .distinctBy { it.url }
    }

    override suspend fun load(url: String): LoadResponse {
        val document = app.get(url).document
        val title = document.selectFirst("h1")?.text()?.trim()
            ?: document.selectFirst("meta[property=og:title]")?.attr("content")
            ?: "Video"
        val poster = fixUrlNull(
            document.selectFirst("meta[property=og:image]")?.attr("content")
        )

        return newMovieLoadResponse(title, url, TvType.NSFW, url) {
            this.posterUrl = poster
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document

        document.select("video source").forEach { source ->
            val videoUrl = source.attr("src")
            if (videoUrl.isNotBlank()) {
                val label = source.attr("label").ifBlank { source.attr("title") }
                callback.invoke(
                    ExtractorLink(
                        source = this.name,
                        name = if (label.isNotBlank()) "${this.name} ($label)" else this.name,
                        url = fixUrl(videoUrl),
                        referer = "$mainUrl/",
                        quality = getQualityFromName(label),
                        isM3u8 = videoUrl.contains(".m3u8")
                    )
                )
            }
        }

        return true
    }
}
