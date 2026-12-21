package net.kravos.vesti.data

import org.json.JSONObject

/**
 * Reddit "top of the day" listing (…/top.json?t=day&raw_json=1) → [Article]s for Zabava.
 * The link is the Reddit post (opens the Reddit app or the site, where videos play); the picture is the
 * post's preview at a phone-friendly width, with its aspect ratio so cards don't jump while it loads.
 */
object Social {
    fun reddit(json: String, src: Source): List<Article> {
        val children = JSONObject(json).getJSONObject("data").getJSONArray("children")
        val out = ArrayList<Article>()
        for (i in 0 until children.length()) {
            val d = children.getJSONObject(i).optJSONObject("data") ?: continue
            runCatching { post(d, src) }.getOrNull()?.let { out += it }
        }
        return out
    }

    private fun post(d: JSONObject, src: Source): Article? {
        if (d.optBoolean("over_18") || d.optBoolean("stickied") || d.optBoolean("spoiler")) return null
        val title = Text.plain(d.optString("title")).trim()
        val permalink = d.optString("permalink")
        if (title.isBlank() || permalink.isBlank()) return null
        val sub = d.optString("subreddit")
        val score = d.optInt("score")
        val hint = d.optString("post_hint")
        val video = d.optBoolean("is_video") || hint.contains("video") ||
            d.optString("domain").let { it.contains("youtube") || it.contains("youtu.be") || it.contains("v.redd.it") || it.contains("streamable") }

        var image: String? = null
        var ratio = 0f
        d.optJSONObject("preview")?.optJSONArray("images")?.optJSONObject(0)?.let { im ->
            // largest rendition up to ~1000 px wide, else the original
            val res = im.optJSONArray("resolutions")
            var best: JSONObject? = null
            if (res != null) for (k in 0 until res.length()) {
                val r = res.getJSONObject(k)
                if (r.optInt("width") <= 1000) best = r
            }
            val pick = best ?: im.optJSONObject("source")
            if (pick != null) {
                image = pick.optString("url").ifBlank { null }
                val w = pick.optInt("width"); val h = pick.optInt("height")
                if (w > 0 && h > 0) ratio = w.toFloat() / h
            }
        }
        if (image == null && d.optBoolean("is_gallery")) {
            val meta = d.optJSONObject("media_metadata")
            val first = d.optJSONObject("gallery_data")?.optJSONArray("items")?.optJSONObject(0)?.optString("media_id")
            val m = first?.let { meta?.optJSONObject(it) } ?: meta?.keys()?.asSequence()?.firstOrNull()?.let { meta.optJSONObject(it) }
            m?.optJSONObject("s")?.let { s ->
                image = s.optString("u").ifBlank { s.optString("gif") }.ifBlank { null }
                val w = s.optInt("x"); val h = s.optInt("y")
                if (w > 0 && h > 0) ratio = w.toFloat() / h
            }
        }
        if (image == null) {
            val u = d.optString("url")
            if (Regex("\\.(jpe?g|png|gif|webp)(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(u)) image = u
        }
        if (image == null) {
            d.optString("thumbnail").takeIf { it.startsWith("http") }?.let { image = it }
        }

        val link = "https://www.reddit.com$permalink"
        val tags = buildSet { add("r/" + sub.lowercase()); if (video) add("video") }
        return Article(
            id = Rss.hash(link),
            sourceId = src.id,
            title = title,
            link = link,
            summary = "r/$sub · ${votes(score)}",
            content = null,
            image = image,
            published = (d.optDouble("created_utc", 0.0) * 1000).toLong().takeIf { it > 0 } ?: System.currentTimeMillis(),
            section = src.section,
            live = false,
            tags = tags,
            score = score,
            ratio = ratio,
        )
    }

    /** 845 → "845 glasova", 12345 → "12,3 hilj. glasova". */
    fun votes(n: Int): String = when {
        n >= 1_000_000 -> String.format(java.util.Locale.ROOT, "%.1f", n / 1_000_000.0).replace('.', ',') + " mil. glasova"
        n >= 1000 -> String.format(java.util.Locale.ROOT, "%.1f", n / 1000.0).replace('.', ',').removeSuffix(",0") + " hilj. glasova"
        n % 10 == 1 && n % 100 != 11 -> "$n glas"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "$n glasa"
        else -> "$n glasova"
    }
}
