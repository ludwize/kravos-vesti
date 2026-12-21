package net.kravos.vesti.data

/**
 * "Popularno" order for Zabava: one stream per subreddit / outlet (posts by votes, articles newest first),
 * taken in turns so no single source fills the screen. Reddit streams go first in each round.
 */
object Fun {
    private const val PER_OUTLET = 25
    fun order(arts: List<Article>): List<Article> {
        val groups = arts.groupBy { a -> if (a.score > 0 || a.tags.any { it.startsWith("r/") }) a.tags.firstOrNull { it.startsWith("r/") } ?: a.sourceId else a.sourceId }
            // outlets that post a lot (Kurir: ~100 a day) keep only their newest 25
            .map { (_, l) -> if (l.any { it.score > 0 }) l.sortedByDescending { it.score } else l.sortedByDescending { it.published }.take(PER_OUTLET) }
            .sortedWith(compareByDescending<List<Article>> { l -> l.first().score }.thenByDescending { it.first().published })
        val total = groups.sumOf { it.size }
        val out = ArrayList<Article>(total)
        var i = 0
        while (out.size < total) {
            for (g in groups) if (i < g.size) out += g[i]
            i++
        }
        return out
    }
}
