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
                    newExtractorLink(
                        source = this.name,
                        name = if (label.isNotBlank()) "${this.name} ($label)" else this.name,
                        url = fixUrl(videoUrl)
                    ) {
                        this.referer = "$mainUrl/"
                        this.quality = getQualityFromName(label)
                    }
                )
            }
        }

        return true
    }
