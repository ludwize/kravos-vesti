package net.kravos.vesti.data

/**
 * "Popularno" order for Zabava: one stream per subreddit / outlet (posts by votes, articles newest first),
 * taken in turns so no single source fills the screen. Reddit streams go first in each round.
 */
object Fun {
    fun order(arts: List<Article>): List<Article> {
        val groups = arts.groupBy { a -> if (a.score > 0 || a.tags.any { it.startsWith("r/") }) a.tags.firstOrNull { it.startsWith("r/") } ?: a.sourceId else a.sourceId }
            .map { (_, l) -> if (l.any { it.score > 0 }) l.sortedByDescending { it.score } else l.sortedByDescending { it.published } }
            .sortedWith(compareByDescending<List<Article>> { l -> l.first().score }.thenByDescending { it.first().published })
        val out = ArrayList<Article>(arts.size)
        var i = 0
        while (out.size < arts.size) {
            for (g in groups) if (i < g.size) out += g[i]
            i++
        }
        return out
    }
}
