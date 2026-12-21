package net.kravos.vesti.data

import android.content.Context
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class Repo(context: Context, private val prefs: Prefs, private val saved: Saved) {
    private val net = Net(context)
    private val raw = ConcurrentHashMap<String, List<Article>>()
    private val failed = ConcurrentHashMap.newKeySet<String>()
    private val bodies = LruCache<String, ArticleBody>(40)
    private val heroes = ConcurrentHashMap<String, String>()
    private val lock = Mutex()

    private val _feed = MutableStateFlow<Feed?>(null)
    val feed: StateFlow<Feed?> = _feed
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing

    /** Paint whatever is on disk from the last session, before the network answers. */
    suspend fun warmStart() {
        if (_feed.value != null) return
        coroutineScope {
            enabled().map { s ->
                async(Dispatchers.IO) {
                    val list = s.feeds.flatMap { url -> net.peek(url)?.let { runCatching { Rss.parse(it, s) }.getOrNull() }.orEmpty() }
                    if (list.isNotEmpty()) raw.putIfAbsent(s.id, list)
                }
            }.awaitAll()
        }
        if (raw.isNotEmpty() && _feed.value == null) rebuild()
    }

    /** Fetch every enabled source in parallel. [force] skips the 4-minute cache (pull-to-refresh). */
    suspend fun refresh(force: Boolean = false) = lock.withLock {
        _refreshing.value = true
        try {
            coroutineScope {
                enabled().map { s -> async { fetch(s, if (force) 0 else 240) } }.awaitAll()
            }
            rebuild()
        } finally {
            _refreshing.value = false
        }
    }

    private suspend fun fetch(s: Source, ttl: Int) {
        var ok = false
        val all = ArrayList<Article>()
        for (url in s.feeds) {
            try {
                val xml = net.get(url, ttl)
                all += withContext(Dispatchers.Default) { Rss.parse(xml, s) }
                ok = true
                if (s.kind != "rss") break // alternative addresses of the same listing
            } catch (e: Exception) {
                Log.w(Http.TAG, "feed ${s.id} failed: ${e.message}")
            }
        }
        if (ok) { raw[s.id] = all; failed.remove(s.id) } else failed.add(s.id)
    }

    private fun enabled(): List<Source> = prefs.sources.value.let { on -> Sources.ALL.filter { it.id in on } }

    /** Re-apply filters and grouping (also called when settings change; no network). */
    suspend fun rebuild() = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        val on = prefs.sources.value
        val hideEnt = prefs.hideEnt.value
        val seen = HashSet<String>()
        val seenTitle = HashSet<String>()
        val arts = ArrayList<Article>()
        for ((sid, list) in raw) {
            if (sid !in on) continue
            val src = Sources.of(sid) ?: continue
            for (a0 in list) {
                if (a0.tags.any { it in src.skip }) continue
                if (src.only.isNotEmpty() && a0.tags.none { it in src.only }) continue
                if (Sources.JUNK_TITLE.containsMatchIn(a0.title)) continue
                if (src.mention.isNotEmpty()) {
                    val t = Text.norm(a0.title + " " + a0.summary)
                    if (src.mention.none { t.contains(it) }) continue
                }
                val isAuto = src.section == Section.AUTO || a0.tags.any { it in Sources.AUTO_TAGS }
                val isHealth = src.section == Section.ZDRAVLJE || a0.tags.any { it in Sources.HEALTH_TAGS }
                if (hideEnt && !isAuto && !isHealth && src.section != Section.LJUBIMCI && src.section != Section.ZABAVA && a0.tags.any { it in Sources.ENT_TAGS }) continue
                val maxAge = if (src.section == Section.NAUKA || src.section == Section.BEOGRAD || src.section == Section.ZDRAVLJE || src.section == Section.ZABAVA) 4 * 86400_000L else 3 * 86400_000L
                if (now - a0.published > maxAge) continue
                val section = when {
                    src.section == Section.SPORT || src.section == Section.NAUKA || src.section == Section.BEOGRAD ||
                        src.section == Section.AUTO || src.section == Section.LJUBIMCI || src.section == Section.ZDRAVLJE ||
                        src.section == Section.ZABAVA -> src.section
                    isAuto -> Section.AUTO
                    isHealth && src.section == Section.SRBIJA -> Section.ZDRAVLJE
                    a0.tags.any { it in Sources.SPORT_TAGS } -> Section.SPORT
                    src.section == Section.SRBIJA && src.lang == "sr" && a0.tags.any { it in Sources.WORLD_TAGS } -> Section.SVET
                    else -> src.section
                }
                val routed = if (section != a0.section) a0.copy(section = section) else a0
                val a = routed.copy(cats = Categories.assign(routed))
                // the same article may sit in Srbija (general feed) and in Beograd (city feed)
                if (!seen.add(a.section.name + a.id)) continue
                if (!seenTitle.add(sid + "|" + Text.norm(a.title))) continue
                arts += a
                // pet stories from any section are also listed under Ljubimci
                if (a.section != Section.LJUBIMCI && src.kind == "rss" && isPet(a.title) && seen.add(Section.LJUBIMCI.name + a.id)) {
                    val pet = a.copy(section = Section.LJUBIMCI)
                    arts += pet.copy(cats = Categories.assign(pet))
                }
            }
        }
        arts.sortByDescending { it.published }
        // Zabava isn't grouped into stories: every post stands alone, in "popular" order
        val (fun_, news) = arts.partition { it.section == Section.ZABAVA }
        val stories = Cluster.build(news)
            .groupBy { it.section }
            .mapValues { (_, l) -> l.sortedByDescending { Cluster.score(it, now) } }
            .toMutableMap()
        if (fun_.isNotEmpty()) stories[Section.ZABAVA] = Fun.order(fun_).map { Story(Section.ZABAVA.name + ":" + it.id, Section.ZABAVA, listOf(it)) }
        _feed.value = Feed(arts, stories, failed.mapNotNull { Sources.of(it)?.name }.sorted(), now)
    }

    private fun isPet(title: String): Boolean {
        val words = Regex("[a-z0-9]+").findAll(Text.norm(title)).map { it.value }.toList()
        return words.any { it in Sources.PET_EXACT } || words.any { w -> Sources.PET_PREFIX.any { w.startsWith(it) } }
    }

    /** Reader text: saved copy → full text in the feed → extracted from the page. */
    suspend fun body(a: Article): ArticleBody {
        bodies.get(a.id)?.let { return it }
        saved.body(a.id)?.let { bodies.put(a.id, it); return it }
        val fromFeed = a.content?.let { c -> withContext(Dispatchers.Default) { Extract.fromFragment(c, a.link, a.title) } }
            ?.takeIf { it.textLength > 1200 }
        val b = fromFeed ?: run {
            val html = net.get(a.link, 6 * 3600, persist = false, memo = false)
            withContext(Dispatchers.Default) { Extract.fromPage(html, a.link, a.title) }
        }
        val withImage = if (b.image == null && a.image != null) b.copy(image = a.image) else b
        bodies.put(a.id, withImage)
        withImage.image?.let { heroes[a.id] = it }
        return withImage
    }

    /** A big picture for hero cards: the feed's image unless it's a tiny thumbnail, else og:image from the page. */
    suspend fun hero(a: Article): String? {
        heroes[a.id]?.let { return it }
        if (a.image != null && !isSmall(a.image)) return a.image
        val src = Sources.of(a.sourceId)
        if (src?.reader == false) return a.image
        val og = runCatching {
            val html = net.get(a.link, 6 * 3600, persist = false, memo = false)
            OG.find(html)?.groupValues?.get(1) ?: OG2.find(html)?.groupValues?.get(1)
        }.getOrNull()?.replace("&amp;", "&")
        val r = og ?: a.image
        if (r != null) heroes[a.id] = r
        return r
    }

    private fun isSmall(u: String) = (u.contains("i.guim.co.uk") && u.contains("width=140")) || u.contains("/thumbs/")

    private companion object {
        val OG = Regex("<meta[^>]+property=[\"']og:image[\"'][^>]*content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
        val OG2 = Regex("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]*property=[\"']og:image[\"']", RegexOption.IGNORE_CASE)
    }
}
