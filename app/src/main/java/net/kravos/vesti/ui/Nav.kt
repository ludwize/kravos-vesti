package net.kravos.vesti.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import net.kravos.vesti.App
import net.kravos.vesti.data.Article
import net.kravos.vesti.data.Section

enum class Tab(val label: String, val section: Section?, val short: String = label) {
    DANAS("Danas", null),
    SRBIJA("Srbija", Section.SRBIJA),
    BEOGRAD("Beograd", Section.BEOGRAD),
    SVET("Svet", Section.SVET),
    NAUKA("Nauka i tehnologija", Section.NAUKA, "Nauka"),
    ZDRAVLJE("Zdravlje", Section.ZDRAVLJE),
    SPORT("Sport", Section.SPORT),
    AUTO("Automobili", Section.AUTO, "Auto"),
    LJUBIMCI("Ljubimci", Section.LJUBIMCI),
    ZABAVA("Zabava", Section.ZABAVA),
    VISE("Više", null);

    companion object {
        /** Bottom bar; every other section is in the top strip and under "Više". */
        val BOTTOM = listOf(DANAS, SRBIJA, SVET, SPORT, VISE)
        /** Sections shown in the scrolling strip at the top of every feed. */
        val STRIP = entries.filter { it != VISE }
    }
}

sealed class Route {
    data class Story(val id: String) : Route()
    data class Reader(val article: Article) : Route()
    data class SourceFeed(val sourceId: String) : Route()
    data object Settings : Route()
    data object Saved : Route()
}

class Navigator {
    val stack = mutableStateListOf<Route>()
    val tab = mutableStateOf(Tab.DANAS)
    fun go(r: Route) { stack.add(r) }
    fun back(): Boolean = if (stack.isNotEmpty()) { stack.removeAt(stack.lastIndex); true } else false
    /**
     * Scroll position of every section's list, kept here (outside the screens) so opening a story or
     * article and coming back lands on the same spot instead of the top.
     */
    private val lists = HashMap<Tab, LazyListState>()
    fun listState(t: Tab): LazyListState = lists.getOrPut(t) { LazyListState() }

    /** Bumped when the already-open tab is tapped again: scroll it back to the top. */
    val reselect = mutableIntStateOf(0)
    fun tab(t: Tab) {
        if (stack.isEmpty() && tab.value == t) reselect.intValue++
        stack.clear(); tab.value = t
    }
}

val LocalNav = staticCompositionLocalOf { Navigator() }
val LocalApp = staticCompositionLocalOf<App> { error("no app") }
