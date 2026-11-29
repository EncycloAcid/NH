package com.nh.hoopscoach.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nh.hoopscoach.game.Analysis
import com.nh.hoopscoach.game.CollegeHistory
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.Odds
import com.nh.hoopscoach.game.Ollama
import com.nh.hoopscoach.game.Player
import com.nh.hoopscoach.game.Pos
import com.nh.hoopscoach.game.Preview
import com.nh.hoopscoach.game.Previews
import com.nh.hoopscoach.game.Season
import com.nh.hoopscoach.game.Story
import com.nh.hoopscoach.game.Team
import com.nh.hoopscoach.game.TvSegment
import com.nh.hoopscoach.game.TvShow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Player mode: the user's player has a page of his own. */
private fun heroPage(lg: League) = lg.playerMode && lg.hero?.teamId?.let { it >= 0 } == true

/** The pages of the issue: section kicker and headline. */
private fun pageIds(lg: League, pv: Preview) = listOf("cover", "inside") +
    (if (heroPage(lg)) listOf("you") else emptyList()) +
    listOf("stories") +
    (if (pv.debates.isNotEmpty()) listOf("debate") else emptyList()) +
    pv.features.indices.map { "f$it" } +
    listOf("title", "top5", "top25", "aa", "positions", "freshmen", "transfers", "breakouts", "confdepth", "power", "midmajors", "report", "coaches", "games", "picks")

private fun pages(lg: League, pv: Preview) = listOf(
    "Cover" to "Preseason Preview",
    "Inside" to "In this issue",
) + (if (heroPage(lg)) listOf("Your player" to (lg.hero?.name ?: "")) else emptyList()) +
listOf(
    "Storylines" to "What to watch",
) + (if (pv.debates.isNotEmpty()) listOf("The debate" to "${TvShow.showName(lg)} picks a side") else emptyList()) +
pv.features.map { "Feature" to it.title } + listOf(
    "The title race" to "Who can win it all",
    "The rankings" to "Top 25: Nos. 1-5",
    "The rankings" to "Top 25: Nos. 6-25",
    "National honors" to "Preseason All-America",
    "Position rankings" to "Best at every spot",
    "Recruiting" to "The freshman class",
    "Transfer portal" to "New faces, last calls",
    "Players to watch" to "Breakouts & sleepers",
    "Conference call" to "${lg.conf(lg.user.confId).name} in depth",
    "Conference call" to "Power rankings",
    "Around the country" to "Mid-major roundup",
    "Team report" to lg.user.school,
    "The sidelines" to "Coaches",
    "Mark your calendar" to "Games to watch",
    "The picks" to "Our predictions",
)

private val NoOdds = Odds(0.0, 0.0, 0.0, 0.0, 0.0, 0, 0)
private fun odds(pv: Preview, t: Team): Odds = pv.odds[t.id] ?: NoOdds
private fun topTeam(lg: League, pv: Preview): Team = lg.team(pv.proj.entries.first { it.value.nat == 1 }.key)
private fun ranked(lg: League, pv: Preview): List<Team> = pv.proj.entries.sortedBy { it.value.nat }.map { lg.team(it.key) }
private fun players(lg: League, ids: List<Int>): List<Player> = ids.mapNotNull { lg.playerOrNull(it) }.filter { it.teamId >= 0 }

/** Odds as a short label: "<1%", "37%". */
internal fun odd(v: Double): String = when {
    v >= 0.995 -> "99%"
    v < 0.01 -> "<1%"
    else -> "${(v * 100).toInt()}%"
}

/** A national percentile as a letter grade. */
private fun letter(p: Double): String = when {
    p >= 0.95 -> "A+"; p >= 0.85 -> "A"; p >= 0.75 -> "A-"; p >= 0.65 -> "B+"; p >= 0.55 -> "B"; p >= 0.45 -> "B-"
    p >= 0.35 -> "C+"; p >= 0.25 -> "C"; p >= 0.15 -> "D"; else -> "F"
}

private fun lastLine(p: Player): String {
    val l = p.career.lastOrNull()
    if (l != null) return " · %.1f ppg last season".format(l.s.ppg)
    return if (p.year == 1) " · Freshman" else " · ${p.cls}"
}

private fun lastStats(p: Player): String {
    val l = p.career.lastOrNull()
    if (l != null) return "%.1f pts · %.1f reb · %.1f ast last season".format(l.s.ppg, l.s.rpg, l.s.apg)
    if (p.year == 1) return if (p.recruitRank > 0) "${p.stars}★ freshman · No. ${p.recruitRank}" else "Freshman · ${p.style.label}"
    return "${p.cls} · ${p.style.label}"
}

/** Where a team finished last season in the final poll (0 = unranked, -1 = no season). */
private fun lastAp(lg: League, t: Team): Int = t.history.lastOrNull()?.takeIf { it.season == lg.season - 1 }?.ap ?: -1

@Composable
fun PreviewScreen(vm: GameViewModel, lg: League) = CollegeMagazine(vm, lg)

/** The long-form issue this replaced (kept for its parts: the Today card and the features still use them). */
@Composable
private fun LongPreviewScreen(vm: GameViewModel, lg: League) {
    val pv = remember(lg, lg.season) { Previews.current(lg) }
    val list = pages(lg, pv)
    val ids = pageIds(lg, pv)
    val pager = rememberPagerState { list.size }
    val scope = rememberCoroutineScope()
    var showIndex by remember { mutableStateOf(false) }
    val go = { i: Int -> scope.launch { pager.animateScrollToPage(i.coerceIn(0, list.lastIndex)) }; Unit }
    val reportIndex = ids.indexOf("report").coerceAtLeast(0)
    // The whole issue is printed: paper, ink, the school's color as the spot color.
    val paper = remember(lg.user.primary, lg.user.secondary) { paperPalette(Color(lg.user.primary), Color(lg.user.secondary)) }
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides paper, LocalPrint provides true) {

    if (showIndex) {
        Dialog(onDismissRequest = { showIndex = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).clip(RoundedCornerShape(20.dp)).background(P.surface).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TABLE OF CONTENTS", style = T.label, color = P.accent, modifier = Modifier.weight(1f))
                    SmallButton("Skip to end") {
                        showIndex = false
                        go(list.lastIndex)
                    }
                    Spacer(Modifier.width(6.dp))
                    SmallButton("Close") { showIndex = false }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    itemsIndexed(list) { idx, (kicker, title) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    showIndex = false
                                    go(idx)
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${idx + 1}", style = T.numSm, color = if (idx == pager.currentPage) P.accent else P.sub, modifier = Modifier.width(32.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, style = T.bodyB, color = if (idx == pager.currentPage) P.accent else P.ink, maxLines = 1)
                                Text(kicker, style = T.small, color = P.sub)
                            }
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(P.bg)) {
        BackBar("Preview ${pv.season}", list[pager.currentPage].second, onBack = { vm.back() }, actions = {
            SmallButton("Contents") { showIndex = true }
        })
        // Thumb index: one tick per page with spring height and smooth color transition.
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            list.indices.forEach { i ->
                val h by animateDpAsState(if (i == pager.currentPage) 6.dp else 4.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "seg")
                val c by animateColorAsState(if (i <= pager.currentPage) P.accent else P.line, tween(260), label = "segc")
                Box(
                    Modifier.weight(1f).height(h).clip(RoundedCornerShape(2.dp))
                        .background(c).clickable { go(i) },
                )
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
            val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // A light page-turn: pages swing around the edge they share.
                    val o = offset.coerceIn(-1f, 1f)
                    cameraDistance = 16f * density
                    transformOrigin = TransformOrigin(if (o > 0) 1f else 0f, 0.5f)
                    rotationY = -o * 28f
                    alpha = 1f - abs(o) * 0.35f
                },
            ) {
                LazyColumn(Modifier.fillMaxSize().background(P.bg).then(if (page == 0) Modifier.popIn(pv.season).sheen() else Modifier)) {
                    val (kicker, title) = list[page]
                    if (page > 0) item { PageHead(kicker, title, page + 1, "Hoops Dynasty Preview · Preseason ${pv.season}") }
                    when (val id = ids[page]) {
                        "cover" -> cover(lg, pv, list.size, onRead = { go(1) }, onGoReport = { go(reportIndex) }, onSkip = { vm.back() })
                        "inside" -> contents(lg, pv, list, go)
                        "you" -> heroSpotlight(vm, lg, pv)
                        "stories" -> storylines(vm, lg, pv)
                        "debate" -> debates(lg, pv)
                        "title" -> titleRace(vm, lg, pv)
                        "top5" -> topFive(vm, lg, pv)
                        "top25" -> restOfTop25(vm, lg, pv)
                        "aa" -> allAmerica(vm, lg, pv)
                        "positions" -> positions(vm, lg)
                        "freshmen" -> freshmen(vm, lg, pv)
                        "transfers" -> transfers(vm, lg, pv)
                        "breakouts" -> breakouts(vm, lg, pv)
                        "confdepth" -> item { ConferenceDepth(vm, lg, pv, lg.user.confId) }
                        "power" -> powerRankings(vm, lg, pv)
                        "midmajors" -> midMajors(vm, lg, pv)
                        "report" -> teamReport(vm, lg, pv)
                        "coaches" -> coaches(vm, lg, pv)
                        "games" -> gamesToWatch(vm, lg, pv)
                        "picks" -> predictions(vm, lg, pv)
                        else -> pv.features.getOrNull(id.removePrefix("f").toIntOrNull() ?: -1)?.let { featurePage(vm, lg, it) }
                    }
                    item {
                        Text(
                            "HOOPS DYNASTY PREVIEW ${pv.season} · ${page + 1}",
                            style = T.label.copy(fontSize = 9.sp), color = P.faint, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        )
                    }
                }
            }
        }
        Hairline()
        Row(Modifier.fillMaxWidth().background(P.bg).padding(horizontal = Gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pager.currentPage == 0) SmallButton("Skip") { vm.back() }
            else SmallButton("‹ Prev", enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }
            Text("${pager.currentPage + 1} / ${list.size}", style = T.numSm, color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            if (pager.currentPage < list.lastIndex) SmallButton("Next ›", primary = true) { go(pager.currentPage + 1) }
            else SmallButton("Close", primary = true) { vm.back() }
        }
    }
    }
}

// ---------- shared pieces ----------

@Composable
internal fun PageHead(kicker: String, title: String, page: Int, running: String = "HOOPS DYNASTY PREVIEW") {
    // The running strip: the magazine's name in white on black, the page number in the spot color.
    Row(Modifier.fillMaxWidth().background(Color(0xFF0D0D0F)).padding(start = Gutter + 4.dp, end = Gutter + 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(running.uppercase(), style = T.label.copy(fontSize = 9.sp, letterSpacing = 2.sp), color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
        Box(Modifier.background(P.accent).padding(horizontal = 6.dp, vertical = 1.dp)) { Text("$page", style = T.numSm.copy(fontSize = 13.sp), color = P.onAccent) }
    }
    Column(Modifier.fillMaxWidth().padding(start = Gutter + 4.dp, end = Gutter + 4.dp, top = 14.dp, bottom = 4.dp)) {
        Box(Modifier.background(P.accent).padding(horizontal = 8.dp, vertical = 3.dp)) { Text(kicker.uppercase(), style = T.label.copy(letterSpacing = 1.5.sp), color = P.onAccent) }
        Spacer(Modifier.height(6.dp))
        Text(title.uppercase(), style = T.hero.copy(fontSize = 42.sp, lineHeight = 41.sp, fontStyle = FontStyle.Italic), color = P.ink)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Box(Modifier.width(72.dp).height(7.dp).background(P.accent))
            Box(Modifier.weight(1f).height(2.dp).background(P.ink))
        }
    }
}

@Composable
internal fun Deck(text: String) {
    Text(text, style = bodyCopy.copy(fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 23.sp), color = P.sub, modifier = Modifier.padding(start = Gutter + 4.dp, end = Gutter + 4.dp, top = 8.dp, bottom = 4.dp))
}

/** A bar that fills in when the page comes into view. */
@Composable
internal fun GrowBar(fraction: Float, modifier: Modifier = Modifier, color: Color = P.accent, height: Dp = 6.dp, track: Color = P.surface2) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val f by animateFloatAsState(if (shown) fraction.coerceIn(0f, 1f) else 0f, tween(800, easing = FastOutSlowInEasing), label = "grow")
    Bar(f, modifier, color, track, height)
}

/** One number over a filling bar: "FINAL FOUR 41%". */
@Composable
internal fun OddsCell(label: String, v: Double, color: Color, modifier: Modifier = Modifier, scale: Double = 1.0) {
    Column(modifier) {
        Text(label.uppercase(), style = T.label.copy(fontSize = 9.sp), color = P.sub, maxLines = 1)
        Text(odd(v), style = T.numSm.copy(fontSize = 22.sp, lineHeight = 24.sp), color = P.ink)
        Spacer(Modifier.height(4.dp))
        GrowBar((v / scale).toFloat(), Modifier.fillMaxWidth(), color, 5.dp)
    }
}

/** Five dots: returning starters. */
@Composable
internal fun StarterDots(n: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(5) { i -> Box(Modifier.size(10.dp).clip(CircleShape).background(if (i < n) color else P.line)) }
    }
}

/** A colored band in a team's colors, for headers. */
@Composable
internal fun TeamBand(t: Team, modifier: Modifier = Modifier, content: @Composable (fg: Color, accent: Color) -> Unit) {
    val primary = teamCard(t)
    val secondary = Color(t.secondary)
    val fg = onColor(primary)
    val accent = if (contrast(secondary, primary) >= 2.2f) secondary else fg
    Column(modifier.fillMaxWidth().background(Brush.linearGradient(listOf(primary, lerp(primary, Color.Black, 0.4f)))).padding(16.dp)) {
        content(fg, accent)
    }
}

@Composable
internal fun Movement(now: Int, last: Int) {
    val (text, color) = when {
        last < 0 -> "—" to P.faint
        last == 0 -> "NEW" to P.accent
        last > now -> "▲${last - now}" to P.good
        last < now -> "▼${now - last}" to P.bad
        else -> "—" to P.faint
    }
    Text(text, style = T.label.copy(fontSize = 10.sp), color = color, modifier = Modifier.width(34.dp), maxLines = 1)
}

// ---------- 1: cover ----------

/** The user's team in the cover's corner. */
@Composable
private fun CollegeUserBox(lg: League, pv: Preview, onClick: (() -> Unit)? = null) {
    val u = lg.user
    val mine = pv.proj.getValue(u.id)
    val uo = odds(pv, u)
    Row(
        Modifier.fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape).background(Color.Black.copy(alpha = 0.28f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamBadge(u, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("YOUR TEAM", style = T.label.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.75f))
            Text("${u.school}: No. ${mine.nat}, ${Previews.ordinal(mine.confRank)} in the ${lg.conf(u.confId).abbr}", style = T.bodyB, color = Color.White, maxLines = 2)
            Text("NCAA ${odd(uo.ncaa)} · ${lg.conf(u.confId).abbr} title ${odd(uo.conf)}", style = T.small, color = Color.White.copy(alpha = 0.85f))
            Text("${uo.lo} to ${uo.hi} wins projected", style = T.small, color = Color.White.copy(alpha = 0.85f))
            if (onClick != null) Text("Team report →", style = T.bodyB.copy(fontSize = 13.sp), color = Color.White, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun LazyListScope.cover(lg: League, pv: Preview, count: Int, onRead: () -> Unit, onGoReport: () -> Unit, onSkip: () -> Unit) {
    // This year's cover design: a feature on the biggest story, the two-horse race, or the classic No. 1 cover.
    val story = pv.cover
    val subject = story?.let { lg.teams.getOrNull(it.teamId) }
    if (pv.coverStyle == 1 && story != null && subject != null) {
        item {
            val lines = pv.stories.filter { it.head != story.head && it.kicker != "Your team" && it.kicker != "Your program" }.take(3).map { it.kicker to it.head }
            FeatureCover("HOOPS DYNASTY", "PRESEASON ${pv.season}", subject, lg.playerOrNull(story.pid)?.takeIf { it.teamId == subject.id } ?: Previews.star(lg, subject), story.kicker, story.head,
                story.body.substringBefore(". ").take(220).trimEnd('.') + ".", lines, count, onRead, onSkip) { CollegeUserBox(lg, pv, onGoReport) }
        }
        return
    }
    val rk = ranked(lg, pv)
    if (pv.coverStyle == 2 && rk.size >= 2) {
        item {
            val a = rk[0]
            val b = rk[1]
            val lines = pv.stories.filter { it.teamId != a.id && it.teamId != b.id && it.kicker != "Your team" && it.kicker != "Your program" }.take(3).map { it.kicker to it.head }
            VersusCover("HOOPS DYNASTY", "PRESEASON ${pv.season}", pv.headline.ifEmpty { "Two teams, one title" }, a, b, odds(pv, a).title, odds(pv, b).title,
                "No. 1 · ${pv.proj.getValue(a.id).w}-${pv.proj.getValue(a.id).l}", "No. 2 · ${pv.proj.getValue(b.id).w}-${pv.proj.getValue(b.id).l}", lines, count, onRead, onSkip) { CollegeUserBox(lg, pv, onGoReport) }
        }
        return
    }
    item {
        val top = topTeam(lg, pv)
        val star = Previews.star(lg, top)
        val to = odds(pv, top)
        val lines = pv.stories.filter { it.kicker != "Your team" && it.kicker != "Your program" && it.kicker != "Spotlight" && it.teamId != top.id }.take(3).map { it.kicker to it.head }
        ClassicCover(
            masthead = "HOOPS DYNASTY", issue = "COLLEGE BASKETBALL PREVIEW · ${pv.season}", footer = "PRESEASON ${pv.season} · ALL 364 TEAMS",
            team = top, star = star, headline = pv.headline.ifEmpty { "The team to beat" },
            name = top.school, label = "NO. 1 · ${odd(to.title)} TO WIN IT ALL",
            dek = listOfNotNull(Previews.coverDek(lg, top), star?.let { "${it.name} · ${it.posLabel} · ${it.cls}" },
                "Projected ${pv.proj.getValue(top.id).w}-${pv.proj.getValue(top.id).l} · Final Four ${odd(to.f4)}").joinToString("\n"),
            sticker = "NO. 1" to "${odd(to.title)} TO WIN IT ALL", lines = lines,
        ) { CollegeUserBox(lg, pv, onGoReport) }
    }
}

// ---------- the user's player and the TV page ----------

/** College player mode: the user's player has a page of his own. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun LazyListScope.heroSpotlight(vm: GameViewModel, lg: League, pv: Preview) {
    val h = lg.hero ?: return
    val t = lg.teams.getOrNull(h.teamId) ?: return
    item {
        Spacer(Modifier.height(6.dp))
        Panel(color = P.hero, onClick = { vm.openPlayer(h.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerJersey(h, t, 96.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("${h.cls.uppercase()} · ${t.school.uppercase()}", style = T.label, color = heroKicker)
                    Text(h.last.uppercase(), style = T.hero.copy(fontSize = 38.sp, lineHeight = 38.sp), color = P.onHero, maxLines = 1)
                    Text("${h.posLabel} · ${h.style.label} · age ${h.age}", style = T.small, color = P.onHero.copy(alpha = 0.85f))
                }
            }
            val tags = listOfNotNull(
                if (h.year == 1 && h.recruitRank > 0) "${h.stars}★ RECRUIT · NO. ${h.recruitRank}" else null,
                if (h.year == 1 && h.recruitRank == 0) "FRESHMAN" else null,
                if (h.year == 4) "SENIOR YEAR" else null,
                if (h in t.plan.slots.mapNotNull { s -> lg.playerOrNull(s.starter) }) "STARTER" else "ROTATION",
            )
            if (tags.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEachIndexed { i, tag -> Tag(tag, if (i == 0) P.gold else P.onHero, filled = i == 0) }
            }
            val l = h.career.lastOrNull()
            Spacer(Modifier.height(14.dp))
            if (l != null) Row(Modifier.fillMaxWidth()) {
                for ((label, v) in listOf("PTS" to l.s.ppg, "REB" to l.s.rpg, "AST" to l.s.apg)) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%.1f".format(v), style = T.num, color = P.onHero)
                    Text("$label LAST SEASON", style = T.label.copy(fontSize = 9.sp), color = P.onHero.copy(alpha = 0.75f))
                }
            } else Text("Our projection: ${Analysis.project(lg, h)}.", style = T.small, color = P.onHero.copy(alpha = 0.9f))
        }
    }
    item {
        val poyAt = pv.poy.indexOfFirst { it.pid == h.id }
        val aaAt = pv.allAmerica.indexOf(h.id)
        val posRank = lg.players.filter { it.teamId >= 0 && it.pos == h.pos }.sortedByDescending { Previews.value(it) }.indexOf(h) + 1
        val confRank = lg.players.filter { it.teamId >= 0 && lg.team(it.teamId).confId == t.confId && it.pos == h.pos }.sortedByDescending { Previews.value(it) }.indexOf(h) + 1
        val to = odds(pv, t)
        val tp = pv.proj.getValue(t.id)
        Section("National outlook")
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Position ranking", style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                Text("No. $posRank nationally (${Previews.ordinal(confRank)} in ${lg.conf(t.confId).abbr})", style = T.small, color = P.sub)
            }
            if (aaAt in 0..14) {
                val teamNum = (aaAt / 5) + 1
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Preseason All-America", style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                    Tag("${Previews.ordinal(teamNum)} team", P.gold, filled = true)
                }
            }
            if (poyAt >= 0) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Player of the Year board", style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                    Text("No. ${poyAt + 1} · ${odd(pv.poy[poyAt].p)}", style = T.small, color = P.sub)
                }
                GrowBar((pv.poy[poyAt].p / 0.5).toFloat(), Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp), P.gold, 5.dp)
            }
            Spacer(Modifier.height(10.dp))
            Text("THE ${t.school.uppercase()}", style = T.label, color = P.accent)
            Text("${tp.w}-${tp.l} projected (${tp.cw}-${tp.cl} ${lg.conf(t.confId).abbr}) · Tourney ${odd(to.ncaa)} · Final Four ${odd(to.f4)}", style = T.small, color = P.ink)
            GrowBar(to.ncaa.toFloat(), Modifier.fillMaxWidth().padding(top = 6.dp), P.accent, 5.dp)
        }
    }
    val mine = pv.stories.filter { it.pid == h.id }
    if (mine.isNotEmpty()) item {
        Section("His stories")
        GroupList(mine) { st ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(st.kicker.uppercase(), style = T.label, color = P.accent)
                Text(st.head, style = T.head, color = P.ink)
                Text(st.body, style = T.small, color = P.sub, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** The preseason TV page: the season's biggest questions, argued. */
private fun LazyListScope.debates(lg: League, pv: Preview) {
    item { Deck("Before a game is played, ${TvShow.showName(lg)} picks a side. One voice argues our projections; the other argues the other side.") }
    pv.debates.forEachIndexed { i, seg ->
        item {
            Spacer(Modifier.height(10.dp))
            Panel(color = P.hero) {
                Text("QUESTION ${i + 1} OF ${pv.debates.size}", style = T.label, color = heroKicker)
                Text(seg.topic, style = T.title.copy(fontSize = 22.sp, lineHeight = 25.sp), color = P.onHero)
                DebateTakes(seg)
            }
        }
    }
}

@Composable
internal fun CoverLine(kicker: String, text: String, fg: Color, accent: Color) {
    Row(Modifier.padding(vertical = 5.dp).height(IntrinsicSize.Min)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(kicker.uppercase(), style = T.label.copy(fontSize = 10.sp), color = accent)
            Text(text, style = T.bodyB, color = fg)
        }
    }
}

// ---------- 2: contents ----------

private fun LazyListScope.contents(lg: League, pv: Preview, list: List<Pair<String, String>>, go: (Int) -> Unit) {
    item {
        Section("From the editor")
        Column(Modifier.padding(horizontal = Gutter + 4.dp)) {
            val letter = pv.aiLetter.ifEmpty { Previews.editorsLetter(lg, pv) }
            letter.forEachIndexed { i, para ->
                if (i == 0 && para.isNotEmpty()) Row(Modifier.padding(vertical = 4.dp)) {
                    // A drop cap opens the letter.
                    Text(para.take(1), style = T.hero.copy(fontSize = 62.sp, lineHeight = 54.sp), color = P.accent, modifier = Modifier.padding(end = 8.dp))
                    Text(para.drop(1), style = bodyCopy.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = P.ink, modifier = Modifier.weight(1f).padding(top = 4.dp))
                } else Text(para, style = bodyCopy, color = P.ink, modifier = Modifier.padding(vertical = 4.dp))
            }
            Text("— The editors", style = bodyCopy.copy(fontStyle = FontStyle.Italic, fontSize = 13.sp), color = P.sub, modifier = Modifier.padding(top = 4.dp))
            if (pv.aiLetter.isNotEmpty()) AiBadge(true, pv.aiLetterBy, Modifier.padding(top = 4.dp))
        }
        // The issue in three numbers.
        val top = topTeam(lg, pv)
        val uo = odds(pv, lg.user)
        val shots = lg.teams.count { odds(pv, it).title >= 0.05 }
        Section("By the numbers")
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter + 4.dp).height(IntrinsicSize.Min)) {
            for ((i, kv) in listOf(
                odd(odds(pv, top).title) to "title odds for No. 1 ${top.school}",
                "$shots" to "teams with a real shot at the title",
                "${uo.lo}-${uo.hi}" to "wins we project for ${lg.user.school}",
            ).withIndex()) {
                if (i > 0) Box(Modifier.padding(horizontal = 10.dp).width(1.dp).fillMaxHeight().background(P.line))
                Column(Modifier.weight(1f)) {
                    Text(kv.first, style = T.hero.copy(fontSize = 40.sp, lineHeight = 40.sp, fontStyle = FontStyle.Italic), color = P.accent, maxLines = 1)
                    Text(kv.second.uppercase(), style = T.label.copy(fontSize = 9.sp, letterSpacing = 0.8.sp, lineHeight = 12.sp), color = P.sub)
                }
            }
        }
        Section("Contents")
        Column(Modifier.padding(horizontal = Gutter + 4.dp)) {
            list.withIndex().drop(2).forEach { (i, pg) ->
                Row(Modifier.fillMaxWidth().clickable { go(i) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(i + 1), style = T.hero.copy(fontSize = 26.sp, lineHeight = 26.sp, fontStyle = FontStyle.Italic), color = P.accent, modifier = Modifier.width(44.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pg.first.uppercase(), style = T.label.copy(fontSize = 9.sp, letterSpacing = 1.5.sp), color = P.sub, maxLines = 1)
                        Text(pg.second, style = T.h2.copy(fontSize = 19.sp, lineHeight = 21.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Hairline()
            }
        }
        Section("How we project")
        Column(Modifier.padding(horizontal = Gutter + 4.dp)) {
            Text("Every team gets a strength rating from its roster (its best players, weighted) and its coach. We play the season 400 times from those ratings and the real schedule: conference tournaments, a 68-team field and the bracket. Projected records are the average; the win range covers 8 seasons in 10.", style = T.small, color = P.ink)
            Spacer(Modifier.height(6.dp))
            Text("Odds are observed frequencies in 400 simulated seasons, not guarantees or measured real-world accuracy. Known absences reduce strength for their expected missed games. The live tracker compares this frozen issue with current results.", style = T.small, color = P.sub)
        }
    }
}

// ---------- 3: storylines ----------

private fun LazyListScope.storylines(vm: GameViewModel, lg: League, pv: Preview) {
    item { Deck("The questions that will decide the season, from our ${pv.stories.size} biggest storylines.") }
    pv.stories.forEachIndexed { i, s ->
        item {
            Spacer(Modifier.height(10.dp))
            StoryCard(vm, lg, s, i, lead = i == 0)
        }
    }
    if (pv.stories.isEmpty()) item { Panel { Text("No storylines this year.", style = bodyCopy, color = P.sub) } }
    if (lg.ollama.enabled) item {
        Spacer(Modifier.height(10.dp))
        var generating by remember { mutableStateOf(false) }
        var genStatus by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        Panel(color = P.accentSoft) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("THE STORY DESK", style = T.label, color = P.accent)
                    Text("Draft from the issue's simulated odds, roster changes, injuries and scheduled rivalries.", style = T.small, color = P.sub)
                }
                Spacer(Modifier.width(8.dp))
                SmallButton(if (generating) "Writing..." else "Generate with ${lg.ollama.shortActionName}", primary = true, enabled = !generating) {
                    generating = true
                    genStatus = "Connecting to ${lg.ollama.providerDisplayName} & generating storylines..."
                    scope.launch {
                        val top = lg.teams.getOrNull(pv.proj.entries.minByOrNull { it.value.nat }?.key ?: 0)?.school ?: "Favorites"
                        val context = "Final Four picks: " + pv.finalFour.joinToString { lg.teams.getOrNull(it)?.school ?: "" }
                        val res = Ollama.generateStorylines(lg.ollama, lg, pv.season, top, lg.user.school, lg.userTeamId, context)
                        generating = false
                        res.onSuccess { newStories ->
                            genStatus = ""
                            vm.act {
                                pv.stories = newStories
                            }
                        }.onFailure { err ->
                            val msg = if (err.message?.contains("timeout", ignoreCase = true) == true) {
                                "Timed out. Your phone may need a lighter model (like qwen2.5:0.5b or smollm2) or more time to load."
                            } else err.message ?: "Failed"
                            genStatus = "Error: $msg"
                            vm.toast("${lg.ollama.providerDisplayName}: $msg")
                        }
                    }
                }
            }
            if (genStatus.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(genStatus, style = T.small.copy(fontSize = 11.sp), color = if (generating) P.accent else P.bad)
            }
            if (com.nh.hoopscoach.game.AiDesk.on(lg.ollama, com.nh.hoopscoach.game.AiDesk.Feature.PREVIEW)) {
                Spacer(Modifier.height(8.dp))
                var rewriting by remember { mutableStateOf(false) }
                SmallButton(if (rewriting) "Rewriting the issue..." else "Rewrite this issue with AI", Modifier.fillMaxWidth(), enabled = !rewriting) {
                    rewriting = true
                    com.nh.hoopscoach.game.AiDesk.maybePreview(lg.ollama, lg, force = true) { rewriting = false; vm.touch() }
                }
                Text("The editor's letter, the top storylines and your team report, rewritten from each team's offseason. Anything that fails the fact check keeps the game's version.",
                    style = T.small.copy(fontSize = 11.sp), color = P.faint, modifier = Modifier.padding(top = 4.dp))
            }
        }
    } else item {
        Spacer(Modifier.height(10.dp))
        var configuring by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        Panel(color = P.surface2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("THE STORY DESK", style = T.label, color = P.accent)
                    Text("Run Ollama on your phone or PC to generate dynamic season storylines.", style = T.small, color = P.sub)
                }
                Spacer(Modifier.width(8.dp))
                SmallButton(if (configuring) "Checking..." else "Auto-Configure", primary = false, enabled = !configuring) {
                    configuring = true
                    scope.launch {
                        val res = Ollama.autoConfigure(lg.ollama.host)
                        configuring = false
                        res.onSuccess { cfg ->
                            vm.act {
                                it.ollama.enabled = true
                                it.ollama.host = cfg.host
                                it.ollama.model = cfg.selectedModel
                            }
                            vm.toast("Ollama auto-configured with ${cfg.selectedModel}!")
                        }.onFailure {
                            vm.push(Route.Settings)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StoryCard(vm: GameViewModel, lg: League, s: Story, i: Int, lead: Boolean) {
    val t = lg.teams.getOrNull(s.teamId)
    val open = when {
        s.pid >= 0 && lg.playerOrNull(s.pid) != null -> ({ vm.openPlayer(s.pid) })
        t != null -> ({ vm.push(Route.TeamPage(t.id)) })
        else -> null
    }
    val mine = t?.id == lg.userTeamId
    if (lead && t != null) {
        Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(if (LocalPrint.current) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(18.dp)).then(if (open != null) Modifier.clickable(onClick = open) else Modifier)) {
            TeamBand(t) { fg, accent ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d · %s".format(i + 1, s.kicker.uppercase()), style = T.label, color = accent, modifier = Modifier.weight(1f))
                    TeamBadge(t, 36.dp)
                    Spacer(Modifier.width(8.dp))
                    AiBadge(s.isAiGenerated && com.nh.hoopscoach.game.ArticleWriting.errors(s.body, lg.ollama).isEmpty(), s.aiProvider, fallbackReason = s.fallbackReason)
                }
                Spacer(Modifier.height(6.dp))
                Text(s.head, style = T.title.copy(fontSize = 30.sp, lineHeight = 31.sp), color = fg)
                Spacer(Modifier.height(8.dp))
                Text(s.body, style = bodyCopy, color = fg.copy(alpha = 0.92f))
            }
        }
        return
    }
    val stripe = t?.let { teamInk(it) } ?: P.accent
    val print = LocalPrint.current
    Row(
        Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(if (print) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(16.dp))
            .background(if (mine) P.accentSoft else if (print) Color.Transparent else P.surface)
            .then(if (open != null) Modifier.clickable(onClick = open) else Modifier).height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(stripe))
        Column(Modifier.weight(1f).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(i + 1), style = T.numSm.copy(fontSize = 16.sp), color = P.faint)
                Spacer(Modifier.width(8.dp))
                Tag(s.kicker.uppercase(), if (mine) P.accent else stripe)
                Spacer(Modifier.weight(1f))
                if (t != null) TeamBadge(t, 28.dp)
                Spacer(Modifier.width(8.dp))
                AiBadge(s.isAiGenerated && com.nh.hoopscoach.game.ArticleWriting.errors(s.body, lg.ollama).isEmpty(), s.aiProvider, fallbackReason = s.fallbackReason)
            }
            Spacer(Modifier.height(6.dp))
            Text(s.head, style = T.h2, color = P.ink)
            Spacer(Modifier.height(4.dp))
            Text(s.body, style = bodyCopy, color = if (print) P.ink.copy(alpha = 0.86f) else P.sub)
        }
    }
}

// ---------- 4: the title race ----------

private fun LazyListScope.titleRace(vm: GameViewModel, lg: League, pv: Preview) {
    val byTitle = lg.teams.filter { odds(pv, it).f4 > 0 }.sortedByDescending { odds(pv, it).title * 10 + odds(pv, it).f4 }
    val max = byTitle.firstOrNull()?.let { odds(pv, it).title }?.coerceAtLeast(0.01) ?: 1.0
    val tiers = listOf(
        "The favorites" to byTitle.filter { odds(pv, it).title >= 0.1 },
        "Contenders" to byTitle.filter { odds(pv, it).title >= 0.04 && odds(pv, it).title < 0.1 },
        "Dark horses" to byTitle.filter { odds(pv, it).title >= 0.01 && odds(pv, it).title < 0.04 }.take(10),
        "Long shots" to byTitle.filter { odds(pv, it).title < 0.01 }.take(6),
    ).filter { it.second.isNotEmpty() }
    item {
        val contenders = byTitle.count { odds(pv, it).title >= 0.05 }
        Deck("We played the season 400 times, from the first tip to the title game. $contenders teams won at least one in twenty.")
    }
    tiers.forEach { (name, teams) ->
        item {
            Section(name)
            GroupList(teams) { t ->
                val o = odds(pv, t)
                Column(Modifier.fillMaxWidth().then(if (t.id == lg.userTeamId) Modifier.background(P.accentSoft) else Modifier).clickable { vm.push(Route.TeamPage(t.id)) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${pv.proj.getValue(t.id).nat}", style = T.numSm.copy(fontSize = 16.sp), color = P.sub, modifier = Modifier.width(30.dp))
                        TeamBadge(t, 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.school, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Final Four ${odd(o.f4)} · Sweet 16 ${odd(o.s16)}", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
                        }
                        Text(odd(o.title), style = T.num.copy(fontSize = 22.sp), color = P.ink)
                    }
                    Spacer(Modifier.height(6.dp))
                    GrowBar((o.title / max).toFloat(), Modifier.fillMaxWidth().padding(start = 30.dp), teamInk(t), 6.dp)
                    if (o.title >= 0.04) Text(remember(t.id, lg.season) { com.nh.hoopscoach.game.Takes.collegeEdge(lg, pv, t) }, style = T.small.copy(fontSize = 12.sp), color = P.sub,
                        modifier = Modifier.padding(start = 30.dp, top = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    item {
        // Where the title is likely to come from, conference by conference.
        val byConf = lg.confs.map { c -> c to c.teamIds.sumOf { odds(pv, lg.team(it)).title } }.sortedByDescending { it.second }
        val shown = byConf.filter { it.second >= 0.02 }.take(7)
        val rest = 1.0 - shown.sumOf { it.second }
        Section("Title odds by conference")
        Panel {
            shown.forEach { (c, v) ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.abbr, style = T.bodyB, color = P.ink, modifier = Modifier.width(64.dp), maxLines = 1)
                    GrowBar(v.toFloat(), Modifier.weight(1f), if (c.id == lg.user.confId) P.accent else P.sub, 10.dp)
                    Text(odd(v), style = T.numSm.copy(fontSize = 15.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                }
            }
            if (rest >= 0.005) Text("Everyone else: ${odd(rest)}", style = T.small, color = P.sub, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ---------- 5-6: top 25 ----------

private fun LazyListScope.topFive(vm: GameViewModel, lg: League, pv: Preview) {
    item { Deck("The five teams with the best shot at cutting down the nets, and what could stop them.") }
    ranked(lg, pv).take(5).forEach { t -> item { Spacer(Modifier.height(12.dp)); TeamFeature(vm, lg, pv, t) } }
}

@Composable
private fun TeamFeature(vm: GameViewModel, lg: League, pv: Preview, t: Team) {
    val pr = pv.proj.getValue(t.id)
    val o = odds(pv, t)
    val star = Previews.star(lg, t)
    val nc = Previews.newcomer(lg, t)
    val (st, ppg) = Previews.returning(lg, t)
    val report = pv.reports[t.id]
    val (forIt, against) = report?.let { it.strength to it.concern } ?: Previews.case(lg, pv, t)
    val (strength, concern) = Previews.scoutingProse(lg, t)
    val last = t.history.lastOrNull()?.takeIf { it.season == lg.season - 1 }
    val ink = teamInk(t)
    Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape).background(P.surface)) {
        Box(Modifier.clickable { vm.push(Route.TeamPage(t.id)) }) {
            TeamBand(t) { fg, accent ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${pr.nat}", style = T.hero.copy(fontSize = 58.sp, lineHeight = 58.sp), color = accent, modifier = Modifier.width(56.dp))
                    TeamBadge(t, 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.school.uppercase(), style = T.title.copy(fontSize = 26.sp, lineHeight = 27.sp), color = fg, maxLines = 2)
                        Text("${t.mascot} · ${lg.conf(t.confId).abbr} · ${Previews.expectation(pv.odds[t.id])}", style = T.small, color = fg.copy(alpha = 0.85f), maxLines = 2)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    listOf(
                        "PROJECTED" to "${pr.w}-${pr.l}",
                        "WIN RANGE" to (if (pv.odds.containsKey(t.id)) "${o.lo}-${o.hi}" else "—"),
                        "LAST SEASON" to (last?.let { "${it.w}-${it.l}" } ?: "—"),
                    ).forEach { (k, v) ->
                        Column(Modifier.weight(1f)) {
                            Text(k, style = T.label.copy(fontSize = 9.sp), color = fg.copy(alpha = 0.75f))
                            Text(v, style = T.numSm, color = fg)
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(16.dp)) {
            Text(com.nh.hoopscoach.game.PreviewWriting.range(o.lo, o.median, o.hi, pr.w + pr.l), style = T.small, color = P.sub)
            pv.reports[t.id]?.let { Text(pv.aiReports[t.id] ?: it.overview, style = bodyCopy, color = P.ink, modifier = Modifier.padding(vertical = 8.dp)) }
            if (pv.aiReports[t.id] != null) AiBadge(true, pv.aiLetterBy)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OddsCell(lg.conf(t.confId).abbr + " title", o.conf, ink, Modifier.weight(1f))
                OddsCell("Final Four", o.f4, ink, Modifier.weight(1f))
                OddsCell("Title", o.title, ink, Modifier.weight(1f), scale = 0.5)
            }
            Spacer(Modifier.height(14.dp))
            if (Previews.hasLastSeason(lg)) Row(verticalAlignment = Alignment.CenterVertically) {
                StarterDots(st, ink)
                Spacer(Modifier.width(10.dp))
                Text("$st of 5 starters back · ${f1(ppg)} ppg returning", style = T.small, color = P.sub)
            } else Text(CollegeHistory.line(lg, t), style = T.small, color = P.sub)
            if (star != null) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.clickable { vm.openPlayer(star.id) }, verticalAlignment = Alignment.CenterVertically) {
                    PlayerJersey(star, t, 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("THE STAR", style = T.label.copy(fontSize = 9.sp), color = P.accent)
                        Text("${star.name} · ${star.posLabel} · ${star.cls} · ${star.style.label}", style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(lastStats(star), style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
                    }
                    Ring(star.ovr, 38.dp, textSize = 14.sp)
                }
            }
            if (nc != null) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.clickable { vm.openPlayer(nc.id) }, verticalAlignment = Alignment.CenterVertically) {
                    PlayerJersey(nc, t, 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("X-FACTOR", style = T.label.copy(fontSize = 9.sp), color = P.accent)
                        Text("${nc.name} · ${nc.posLabel} · ${nc.cls}", style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (Previews.isTransfer(nc)) "Transfer from ${Previews.cameFrom(lg, nc)}" else "${nc.stars}-star freshman, No. ${nc.recruitRank} recruit", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
                    }
                    Ring(nc.ovr, 38.dp, textSize = 14.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("WHY THEY'LL WIN IT", style = T.label, color = P.good)
            Text(forIt, style = bodyCopy, color = P.ink)
            Spacer(Modifier.height(8.dp))
            Text("WHY THEY WON'T", style = T.label, color = P.warn)
            Text(against, style = bodyCopy, color = P.ink)
            Spacer(Modifier.height(10.dp))
            if (report == null) {
                Text(strength, style = T.small, color = P.good)
                Text(concern, style = T.small, color = P.warn)
            }
        }
    }
}

private fun LazyListScope.restOfTop25(vm: GameViewModel, lg: League, pv: Preview) {
    val r = ranked(lg, pv)
    item {
        Deck("Nos. 6 through 25, with how far each moved from last season's final poll.")
        Spacer(Modifier.height(8.dp))
        GroupList(r.subList(5, 25)) { t -> RankRow(vm, lg, pv, t) }
        Section("Also receiving votes")
        Text(r.subList(25, 35).joinToString(", ") { it.school }, style = bodyCopy, color = P.ink, modifier = Modifier.padding(horizontal = Gutter + 4.dp))
        val u = lg.user
        if (pv.proj.getValue(u.id).nat > 25) {
            Section("Your team")
            GroupList(listOf(u)) { t -> RankRow(vm, lg, pv, t) }
        }
    }
}

@Composable
private fun RankRow(vm: GameViewModel, lg: League, pv: Preview, t: Team) {
    var expanded by remember { mutableStateOf(false) }
    val pr = pv.proj.getValue(t.id)
    val o = odds(pv, t)
    val mine = t.id == lg.userTeamId
    Column(
        Modifier.fillMaxWidth().then(if (mine) Modifier.background(P.accentSoft) else Modifier)
            .clickable { expanded = !expanded }.padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${pr.nat}", style = T.num.copy(fontSize = 24.sp), color = if (mine) P.accent else P.ink, modifier = Modifier.width(40.dp))
            Movement(pr.nat, lastAp(lg, t))
            TeamBadge(t, 30.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.school, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(lg.conf(t.confId).abbr + " · proj. ${pr.w}-${pr.l}" + if (t.gp > 0) " · now ${t.record}${if (t.ap > 0) ", AP #${t.ap}" else ""}" else "", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(odd(o.f4), style = T.numSm.copy(fontSize = 16.sp), color = P.ink)
                Text("FINAL 4", style = T.label.copy(fontSize = 9.sp), color = P.faint)
            }
        }
        val last = t.history.lastOrNull()?.takeIf { it.season == lg.season - 1 }
        val take = pv.aiReports[t.id] ?: pv.reports[t.id]?.overview ?: remember(t.id, lg.season) { com.nh.hoopscoach.game.Takes.college(lg, pv, t, 3) }
        Column(Modifier.padding(start = 74.dp, top = 6.dp)) {
            if (last != null) Text("Last season: ${last.w}-${last.l}, ${last.result.ifEmpty { "no postseason" }}", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(take, style = T.small, color = P.ink, modifier = Modifier.padding(top = 2.dp))
            Text(com.nh.hoopscoach.game.PreviewWriting.range(o.lo, o.median, o.hi, pr.w + pr.l), style = T.small, color = P.sub)
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                val star = lg.rosterOf(t).maxByOrNull { it.ovr }
                val newcomer = lg.rosterOf(t).filter { Previews.isNewcomer(it) }.maxByOrNull { it.ovr }
                if (star != null) {
                    Text("STAR · ${star.name} (${star.posLabel}, ${star.cls})", style = T.label.copy(fontSize = 10.sp), color = P.accent)
                    Text("Projected ${Analysis.project(lg, star).short}.", style = T.small, color = P.ink)
                }
                if (newcomer != null) {
                    Spacer(Modifier.height(4.dp))
                    val source = if (newcomer.year == 1) "${newcomer.stars}★ recruit" else "Transfer"
                    Text("NEWCOMER · ${newcomer.name} ($source)", style = T.label.copy(fontSize = 10.sp), color = P.sub)
                }
                Spacer(Modifier.height(4.dp))
                Text("MARCH ODDS · Dance ${odd(o.ncaa)} · Final 4 ${odd(o.f4)} · Title ${odd(o.title)} · Range ${o.lo}-${o.hi} W", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().background(P.surface2).clickable { vm.push(Route.TeamPage(t.id)) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Full ${t.school} team page", style = T.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = P.accent, modifier = Modifier.weight(1f))
                    Chevron()
                }
            }
        }
    }
}

// ---------- 7: all-america ----------

private fun LazyListScope.allAmerica(vm: GameViewModel, lg: League, pv: Preview) {
    val aa = players(lg, pv.allAmerica)
    item { Deck("The best players in the country, before a single game is played.") }
    (pv.poy.firstOrNull()?.let { lg.playerOrNull(it.pid) }?.takeIf { it.teamId >= 0 } ?: aa.firstOrNull())?.let { p ->
        item {
            val t = lg.team(p.teamId)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape).clickable { vm.openPlayer(p.id) }) {
                TeamBand(t) { fg, accent ->
                    Text("PRESEASON PLAYER OF THE YEAR", style = T.label, color = accent)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerJersey(p, t, 84.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name.uppercase(), style = T.title.copy(fontSize = 28.sp, lineHeight = 29.sp), color = fg)
                            Text("${t.school} · ${p.posLabel} · ${p.cls}", style = T.small, color = fg.copy(alpha = 0.85f))
                            Text(lastStats(p), style = T.small, color = fg.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }
    }
    listOf("First team" to aa.take(5), "Second team" to aa.drop(5).take(5), "Third team" to aa.drop(10).take(5)).forEach { (title, list) ->
        if (list.isNotEmpty()) item {
            Section(title)
            GroupList(list, inset = 70.dp) { p -> PlayerLine(vm, lg, lg.team(p.teamId), p, "${lg.team(p.teamId).school} · ${p.posLabel} · ${p.cls}\n${lastStats(p)}") }
        }
    }
    if (pv.poy.isNotEmpty()) item {
        Section("Player of the Year odds")
        val max = pv.poy.maxOf { it.p }.coerceAtLeast(0.01)
        GroupList(pv.poy.mapNotNull { o -> lg.playerOrNull(o.pid)?.takeIf { it.teamId >= 0 }?.let { it to o.p } }) { (p, v) ->
            Column(Modifier.fillMaxWidth().clickable { vm.openPlayer(p.id) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamBadge(lg.team(p.teamId), 26.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = T.bodyB, color = P.ink, maxLines = 1)
                        Text("${lg.team(p.teamId).school} · ${p.posLabel} · ${p.cls}", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
                    }
                    Text(odd(v), style = T.numSm, color = P.ink)
                }
                Spacer(Modifier.height(6.dp))
                GrowBar((v / max).toFloat(), Modifier.fillMaxWidth().padding(start = 36.dp), teamInk(lg.team(p.teamId)), 5.dp)
            }
        }
    }
    item {
        Section("Award picks")
        val picks = listOfNotNull(
            lg.playerOrNull(pv.dpoy)?.takeIf { it.teamId >= 0 }?.let { "Defensive Player of the Year" to it },
            players(lg, pv.freshmen).firstOrNull()?.let { "Freshman of the Year" to it },
        )
        GroupList(picks, inset = 70.dp) { (award, p) -> PlayerLine(vm, lg, lg.team(p.teamId), p, "$award · ${lg.team(p.teamId).school}") }
    }
}

// ---------- 8: position rankings ----------

private fun LazyListScope.positions(vm: GameViewModel, lg: League) {
    val active = lg.players.filter { it.teamId >= 0 }
    item { Deck("The top five at every position, and where your best player at each spot ranks.") }
    listOf(Pos.PG to "Point guards", Pos.SG to "Shooting guards", Pos.SF to "Small forwards", Pos.PF to "Power forwards", Pos.C to "Centers").forEach { (pos, name) ->
        item {
            val list = active.filter { it.pos == pos }.sortedByDescending { Previews.value(it) }
            Section(name)
            GroupList(list.take(5).withIndex().toList(), inset = 92.dp) { (i, p) ->
                PositionRow(vm, lg, p, i + 1)
            }
            val mineIdx = list.indexOfFirst { it.teamId == lg.userTeamId }
            if (mineIdx >= 5) {
                Spacer(Modifier.height(6.dp))
                GroupList(listOf(list[mineIdx]), inset = 92.dp) { p -> PositionRow(vm, lg, p, mineIdx + 1) }
            }
        }
    }
}

@Composable
private fun PositionRow(vm: GameViewModel, lg: League, p: Player, rank: Int) {
    val t = lg.team(p.teamId)
    val mine = p.teamId == lg.userTeamId
    ListRow(onClick = { vm.openPlayer(p.id) }, modifier = if (mine || p.id == lg.heroId) Modifier.background(P.accentSoft) else Modifier) {
        Text("$rank", style = T.numSm, color = if (rank <= 5) P.accent else P.sub, modifier = Modifier.width(36.dp))
        PlayerJersey(p, t, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${t.school} · ${p.cls} · ${p.style.label}", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Ring(p.ovr, 38.dp, textSize = 14.sp)
    }
}

// ---------- 9: freshmen ----------

private fun LazyListScope.freshmen(vm: GameViewModel, lg: League, pv: Preview) {
    val classes = lg.teams.map { t ->
        val fr = lg.rosterOf(t).filter { it.year == 1 && it.recruitRank > 0 }
        Triple(t, fr, fr.sumOf { it.stars * it.stars })
    }.filter { it.second.isNotEmpty() }.sortedByDescending { it.third }.take(8)
    item {
        Deck("Who won recruiting, and the freshmen who could start from day one.")
        Section("Top recruiting classes")
        val max = classes.firstOrNull()?.third?.coerceAtLeast(1) ?: 1
        GroupList(classes.withIndex().toList()) { (i, c) ->
            val (t, fr, pts) = c
            val five = fr.count { it.stars == 5 }
            val four = fr.count { it.stars == 4 }
            Column(Modifier.fillMaxWidth().then(if (t.id == lg.userTeamId) Modifier.background(P.accentSoft) else Modifier).clickable { vm.push(Route.TeamPage(t.id)) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = T.numSm, color = P.accent, modifier = Modifier.width(30.dp))
                    TeamBadge(t, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.school, style = T.bodyB, color = P.ink)
                        Text(listOfNotNull(if (five > 0) "$five five-star" else null, if (four > 0) "$four four-star" else null, "${fr.size} signees").joinToString(" · "), style = T.small, color = P.sub)
                    }
                    Text(fr.maxBy { it.ovr }.last, style = T.small, color = P.sub)
                }
                Spacer(Modifier.height(6.dp))
                GrowBar(pts / max.toFloat(), Modifier.fillMaxWidth().padding(start = 30.dp), teamInk(t), 5.dp)
            }
        }
        Section("Top 10 freshmen")
        GroupList(players(lg, pv.freshmen), inset = 70.dp) { p ->
            PlayerLine(vm, lg, lg.team(p.teamId), p, "No. ${p.recruitRank} recruit · ${lg.team(p.teamId).school}\n${p.posLabel} · ${p.hometown}") {
                Column(horizontalAlignment = Alignment.End) {
                    Ring(p.ovr, 38.dp, textSize = 14.sp)
                    Stars(p.stars, 10.sp)
                }
            }
        }
    }
}

// ---------- 10: transfers ----------

private fun LazyListScope.transfers(vm: GameViewModel, lg: League, pv: Preview) {
    val list = players(lg, pv.transfers)
    val winners = Previews.portalWinners(lg)
    item {
        Deck("The portal moves that matter most, the teams starting over and the seniors taking their last ride.")
        Section("Impact transfers")
        if (list.isEmpty()) Panel { Text("A quiet portal: no impact transfers moved this offseason, so rosters stayed together.", style = bodyCopy, color = P.sub) }
        GroupList(list, inset = 70.dp) { p ->
            PlayerLine(vm, lg, lg.team(p.teamId), p, "${Previews.cameFrom(lg, p)} → ${lg.team(p.teamId).school} · ${p.posLabel}\n${lastStats(p)}")
        }
        if (winners.isNotEmpty()) {
            Section("Portal winners")
            GroupList(winners) { (t, ps) ->
                ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                    TeamBadge(t, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.school, style = T.bodyB, color = P.ink)
                        val scale = LocalRatingScale.current
                        Text(ps.take(3).joinToString(", ") { "${it.last} (${scale(it.ovr)})" }, style = T.small, color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("+${ps.size}", style = T.numSm, color = P.good)
                }
            }
        }
        // Good programs that lost the most.
        val rebuild = lg.teams.filter { lastAp(lg, it) > 0 || it.prestige >= 70 }
            .map { it to Previews.returning(lg, it) }.sortedWith(compareBy({ it.second.first }, { it.second.second })).take(5)
        if (rebuild.isNotEmpty() && Previews.hasLastSeason(lg)) {
            Section("Starting over")
            GroupList(rebuild) { (t, back) ->
                ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                    TeamBadge(t, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.school, style = T.bodyB, color = P.ink, maxLines = 1)
                        Text("${f1(back.second)} ppg back · No. ${pv.proj.getValue(t.id).nat} now", style = T.small, color = P.sub)
                    }
                    StarterDots(back.first, P.warn)
                }
            }
        }
        val seniors = lg.teams.flatMap { lg.rosterOf(it) }.filter { it.year >= 4 && !it.walkOn }.sortedByDescending { it.ovr }.take(8)
        if (seniors.isNotEmpty()) {
            Section("Last call: top seniors")
            GroupList(seniors, inset = 70.dp) { p -> PlayerLine(vm, lg, lg.team(p.teamId), p, "${lg.team(p.teamId).school} · ${p.posLabel} · final season\n${lastStats(p)}") }
        }
    }
}

// ---------- 11: breakouts ----------

private fun LazyListScope.breakouts(vm: GameViewModel, lg: League, pv: Preview) {
    item {
        Deck("Next year's All-Americans, and stars hiding in plain sight.")
        Section("Breakout candidates")
        GroupList(players(lg, pv.breakouts), inset = 70.dp) { p ->
            PlayerLine(vm, lg, lg.team(p.teamId), p, "${lg.team(p.teamId).school} · ${p.posLabel} · ${p.cls}\n${Previews.breakoutLine(p)}")
        }
        Section("Under the radar")
        GroupList(players(lg, pv.underRadar), inset = 70.dp) { p ->
            PlayerLine(vm, lg, lg.team(p.teamId), p, "${lg.team(p.teamId).school} (${lg.conf(lg.team(p.teamId).confId).abbr}) · ${p.posLabel} · ${p.cls}\n${Previews.sleeperLine(lg, p)}")
        }
    }
}

// ---------- 12-14: conferences ----------

@Composable
private fun ConferenceDepth(vm: GameViewModel, lg: League, pv: Preview, confId: Int) {
    val c = lg.conf(confId)
    val started = lg.teams.any { it.cw + it.cl > 0 }
    val now = if (started) Season.standings(lg, c.id).withIndex().associate { (i, t) -> t.id to i + 1 } else emptyMap()
    val order = c.teamIds.map { lg.team(it) }.sortedBy { pv.proj.getValue(it.id).confRank }
    Deck("Predicted order of finish, every team's chance to win the league and a word on each.")
    Spacer(Modifier.height(8.dp))
    Panel {
        Row {
            Stat("Projected bids", f1(pv.bids[c.id] ?: 0.0), Modifier.weight(1f), style = T.numSm)
            Stat("Title favorite", order.firstOrNull()?.abbr ?: "—", Modifier.weight(1f), style = T.numSm)
            Stat("Its odds", order.firstOrNull()?.let { odd(odds(pv, it).conf) } ?: "—", Modifier.weight(1f), style = T.numSm)
        }
    }
    pv.confPoy[c.id]?.let { lg.playerOrNull(it) }?.takeIf { it.teamId >= 0 }?.let { p ->
        Spacer(Modifier.height(8.dp))
        Panel(onClick = { vm.openPlayer(p.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerJersey(p, lg.team(p.teamId), 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("PRESEASON PLAYER OF THE YEAR", style = T.label.copy(fontSize = 10.sp), color = P.accent)
                    Text(p.name, style = T.head, color = P.ink)
                    Text("${lg.team(p.teamId).school} · ${p.posLabel} · ${p.cls}${lastLine(p)}", style = T.small, color = P.sub)
                }
                Ring(p.ovr, 44.dp)
            }
        }
    }
    Section("Predicted finish")
    val max = order.maxOfOrNull { odds(pv, it).conf }?.coerceAtLeast(0.01) ?: 1.0
    GroupList(order) { t ->
        val pr = pv.proj.getValue(t.id)
        val o = odds(pv, t)
        val mine = t.id == lg.userTeamId
        Column(Modifier.fillMaxWidth().then(if (mine) Modifier.background(P.accentSoft) else Modifier).clickable { vm.push(Route.TeamPage(t.id)) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${pr.confRank}", style = T.numSm, color = if (mine) P.accent else P.sub, modifier = Modifier.width(30.dp))
                TeamBadge(t, 26.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.school, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pr.cw}-${pr.cl} in league · ${pr.w}-${pr.l} overall · NCAA ${odd(o.ncaa)}", style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(odd(o.conf), style = T.numSm.copy(fontSize = 16.sp), color = P.ink)
                    if (started) {
                        val n = now[t.id] ?: 0
                        Text("now ${Previews.ordinal(n)}", style = T.small.copy(fontSize = 11.sp), color = when { n < pr.confRank -> P.good; n > pr.confRank -> P.bad; else -> P.sub })
                    }
                }
            }
            Spacer(Modifier.height(5.dp))
            GrowBar((o.conf / max).toFloat(), Modifier.fillMaxWidth().padding(start = 66.dp), teamInk(t), 4.dp)
            Text(Previews.confLine(lg, t, pr.confRank), style = T.small, color = P.sub, modifier = Modifier.padding(start = 66.dp, top = 4.dp))
        }
    }
    Text("Right column: chance to win the regular-season title.", style = T.small, color = P.sub, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 8.dp))
}

private fun LazyListScope.powerRankings(vm: GameViewModel, lg: League, pv: Preview) {
    val strength = lg.confs.map { c -> c to c.teamIds.map { lg.team(it).elo }.sortedDescending().take(8).average() }.sortedByDescending { it.second }
    item {
        Deck("Every league ranked by its best eight teams, with the NCAA bids we expect it to earn.")
        Section("Conference power rankings")
        val hi = strength.first().second
        val lo = strength.last().second
        GroupList(strength.take(12).withIndex().toList()) { (i, cs) ->
            val (c, v) = cs
            Column(Modifier.fillMaxWidth().then(if (c.id == lg.user.confId) Modifier.background(P.accentSoft) else Modifier).padding(horizontal = 14.dp, vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = T.numSm.copy(fontSize = 16.sp), color = P.accent, modifier = Modifier.width(30.dp))
                    Text(c.name, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${f1(pv.bids[c.id] ?: 0.0)} bids", style = T.small, color = P.sub)
                }
                Spacer(Modifier.height(5.dp))
                GrowBar(((v - lo) / (hi - lo).coerceAtLeast(1.0)).toFloat().coerceAtLeast(0.03f), Modifier.fillMaxWidth().padding(start = 30.dp), if (c.id == lg.user.confId) P.accent else P.sub, 6.dp)
            }
        }
    }
    lg.confs.filter { it.tier == 0 && it.id != lg.user.confId }.forEach { c ->
        item {
            val order = c.teamIds.map { lg.team(it) }.sortedBy { pv.proj.getValue(it.id).confRank }
            Section(c.name)
            GroupList(order.take(4)) { t ->
                val pr = pv.proj.getValue(t.id)
                ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                    Text("${pr.confRank}", style = T.numSm, color = P.sub, modifier = Modifier.width(30.dp))
                    TeamBadge(t, 26.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(t.school, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (pr.confRank == 1) Tag("PICK", P.gold)
                    Spacer(Modifier.width(8.dp))
                    Text(odd(odds(pv, t).conf), style = T.numSm.copy(fontSize = 15.sp), color = P.ink)
                }
            }
            pv.confPoy[c.id]?.let { lg.playerOrNull(it) }?.takeIf { it.teamId >= 0 }?.let { p ->
                Text("Player of the Year pick: ${p.name}, ${lg.team(p.teamId).school}", style = T.small, color = P.accent, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 6.dp))
            }
        }
    }
}

private fun LazyListScope.midMajors(vm: GameViewModel, lg: League, pv: Preview) {
    item {
        Deck("Every other league in one place: our pick, its chance to go dancing and the player to watch.")
        Spacer(Modifier.height(8.dp))
        GroupList(lg.confs.filter { it.tier >= 1 && it.id != lg.user.confId }.sortedByDescending { c -> c.teamIds.maxOf { lg.team(it).elo } }) { c ->
            val pick = c.teamIds.map { lg.team(it) }.minBy { pv.proj.getValue(it.id).confRank }
            val poy = pv.confPoy[c.id]?.let { lg.playerOrNull(it) }?.takeIf { it.teamId >= 0 }
            ListRow(onClick = { vm.push(Route.TeamPage(pick.id)) }) {
                Text(c.abbr, style = T.numSm.copy(fontSize = 15.sp), color = P.accent, modifier = Modifier.width(58.dp), maxLines = 1)
                TeamBadge(pick, 26.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(pick.school, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (poy != null) Text("POY: ${poy.name}, ${lg.team(poy.teamId).abbr}", style = T.small, color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(pv.reports[pick.id]?.conference ?: remember(pick.id, lg.season) { com.nh.hoopscoach.game.Takes.college(lg, pv, pick, 1) }, style = T.small.copy(fontSize = 12.sp), color = P.ink)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(odd(odds(pv, pick).ncaa), style = T.numSm.copy(fontSize = 15.sp), color = P.ink)
                    Text("NCAA", style = T.label.copy(fontSize = 9.sp), color = P.faint)
                }
            }
        }
    }
}

// ---------- 15: team report ----------

private fun LazyListScope.teamReport(vm: GameViewModel, lg: League, pv: Preview) {
    val u = lg.user
    val pr = pv.proj.getValue(u.id)
    val o = odds(pv, u)
    val roster = lg.rosterOf(u)
    val starters = u.plan.slots.mapNotNull { s -> roster.firstOrNull { it.id == s.starter } }
    val bench = u.plan.slots.mapNotNull { s -> roster.firstOrNull { it.id == s.reserve } }
    val newcomers = roster.filter { Previews.isNewcomer(it) }.sortedByDescending { it.ovr }
    val (st, ppg) = Previews.returning(lg, u)
    item {
        val ink = teamInk(u)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.padding(horizontal = Gutter).fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape).background(P.surface)) {
            TeamBand(u) { fg, accent ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamBadge(u, 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Previews.expectation(pv.odds[u.id]).uppercase(), style = T.label, color = accent)
                        Text("${u.school} ${u.mascot}".uppercase(), style = T.title.copy(fontSize = 24.sp, lineHeight = 25.sp), color = fg)
                        Text("Coach ${lg.userCoach.name}", style = T.small, color = fg.copy(alpha = 0.85f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    listOf("NATIONAL" to "No. ${pr.nat}", lg.conf(u.confId).abbr to Previews.ordinal(pr.confRank), "PROJECTED" to "${pr.w}-${pr.l}", "RANGE" to (if (pv.odds.containsKey(u.id)) "${o.lo}-${o.hi} W" else "—")).forEach { (k, v) ->
                        Column(Modifier.weight(1f)) {
                            Text(k, style = T.label.copy(fontSize = 9.sp), color = fg.copy(alpha = 0.75f), maxLines = 1)
                            Text(v, style = T.numSm.copy(fontSize = 17.sp), color = fg, maxLines = 1)
                        }
                    }
                }
            }
            Column(Modifier.padding(16.dp)) {
                Text("SEASON ODDS", style = T.label, color = P.sub)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OddsCell("${lg.conf(u.confId).abbr} title", o.conf, ink, Modifier.weight(1f))
                    OddsCell("NCAA bid", o.ncaa, ink, Modifier.weight(1f))
                    OddsCell("Sweet 16", o.s16, ink, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OddsCell("Final Four", o.f4, ink, Modifier.weight(1f))
                    OddsCell("Title", o.title, ink, Modifier.weight(1f))
                    val known = Previews.hasLastSeason(lg)
                    Column(Modifier.weight(1f)) {
                        if (known) {
                            Text("STARTERS BACK", style = T.label.copy(fontSize = 9.sp), color = P.sub, maxLines = 1)
                            Text("$st of 5", style = T.numSm.copy(fontSize = 22.sp, lineHeight = 24.sp), color = P.ink)
                            Spacer(Modifier.height(4.dp))
                            StarterDots(st, ink)
                        } else {
                            Text("NATIONAL TITLES", style = T.label.copy(fontSize = 9.sp), color = P.sub, maxLines = 1)
                            Text("${CollegeHistory.titles(lg, u).size}", style = T.numSm.copy(fontSize = 22.sp, lineHeight = 24.sp), color = P.ink)
                        }
                    }
                }
                Text(com.nh.hoopscoach.game.PreviewWriting.range(o.lo, o.median, o.hi, pr.w + pr.l), style = T.small, color = P.sub, modifier = Modifier.padding(top = 10.dp))
                Text(com.nh.hoopscoach.game.PreviewWriting.chance(o.ncaa, "an NCAA bid"), style = T.small, color = P.ink)
                Text("Odds are frequencies from 400 simulated seasons, not guarantees.", style = T.small, color = P.sub)
                Text(if (Previews.hasLastSeason(lg)) "${f1(ppg)} points a game return from last season." else CollegeHistory.line(lg, u), style = T.small, color = P.sub, modifier = Modifier.padding(top = 10.dp))
                if (u.gp > 0) {
                    val confPart = if (u.cw + u.cl > 0) ", ${Previews.ordinal(Season.standings(lg, u.confId).indexOf(u) + 1)} in the ${lg.conf(u.confId).abbr}" else ""
                    Text("So far: ${u.record}${if (u.ap > 0) ", AP No. ${u.ap}" else ""}$confPart.", style = T.small, color = P.accent, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Section("Scouting grades")
        val peers = lg.teams.filter { abs(pv.proj.getValue(it.id).nat - pr.nat) <= 30 }
        Panel {
            Previews.profile(lg, u, peers).forEach { (area, p) ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitText(area, T.small, P.ink, Modifier.width(132.dp), minScale = 0.8f)
                    GrowBar(p.toFloat().coerceAtLeast(0.03f), Modifier.weight(1f), when { p >= 0.66 -> P.good; p >= 0.33 -> P.accent; else -> P.warn }, 8.dp)
                    Text(letter(p), style = T.numSm.copy(fontSize = 16.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(38.dp))
                }
            }
            Text("Each area graded against the ${peers.size - 1} teams closest to ${u.school} in our rankings.", style = T.small.copy(fontSize = 12.sp), color = P.sub, modifier = Modifier.padding(top = 6.dp))
        }
        Section("Key questions")
        GroupList(Previews.questions(lg, pv, u).withIndex().toList()) { (i, q) ->
            ListRow {
                Text("${i + 1}", style = T.num.copy(fontSize = 22.sp), color = P.accent, modifier = Modifier.width(30.dp))
                Text(q, style = bodyCopy, color = P.ink, modifier = Modifier.weight(1f))
            }
        }
        Section("Projected starting five")
        GroupList(starters, inset = 70.dp) { p -> PlayerLine(vm, lg, u, p, "${p.posLabel} · ${p.cls} · ${p.style.label}\n${lastStats(p)}") }
        if (bench.isNotEmpty()) {
            Section("Off the bench")
            GroupList(bench, inset = 70.dp) { p -> PlayerLine(vm, lg, u, p, "${p.posLabel} · ${p.cls} · ${p.style.label}") }
        }
        if (newcomers.isNotEmpty()) {
            Section("Newcomers")
            GroupList(newcomers.take(5), inset = 70.dp) { p ->
                val from = p.career.lastOrNull()?.teamId?.takeIf { it >= 0 && it != u.id }?.let { "Transfer from ${lg.team(it).school}" } ?: if (p.recruitRank > 0) "${p.stars}★ freshman · No. ${p.recruitRank}" else "Walk-on"
                PlayerLine(vm, lg, u, p, "${p.posLabel} · $from")
            }
        }
        val circle = lg.games.filter { it.involves(u.id) && it.day <= com.nh.hoopscoach.game.Schedule.REG_DAYS }
            .filter { g -> lg.rivalry(g) != null || pv.proj.getValue(g.opp(u.id)).nat <= 25 }.sortedBy { it.day }.take(6)
        if (circle.isNotEmpty()) {
            Section("Circle these dates")
            GroupList(circle) { g ->
                val opp = lg.team(g.opp(u.id))
                val win = com.nh.hoopscoach.game.Rankings.winProbFor(lg, g, u.id)
                ListRow(onClick = { if (g.played) vm.push(Route.Box(g.id)) else vm.push(Route.TeamPage(opp.id)) }) {
                    Text("G${g.day}", style = T.numSm.copy(fontSize = 15.sp), color = P.sub, modifier = Modifier.width(40.dp))
                    Text(g.site(u.id).let { if (it == "N") "vs" else it }, style = T.small, color = P.sub, modifier = Modifier.width(24.dp))
                    TeamBadge(opp, 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(opp.school, style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(lg.rivalry(g)?.title ?: "No. ${pv.proj.getValue(opp.id).nat}", style = T.small.copy(fontSize = 12.sp), color = if (lg.rivalry(g) != null) P.bad else P.sub, maxLines = 1)
                    }
                    if (g.played) Text(if ((g.home == u.id) == (g.hs > g.aws)) "W" else "L", style = T.numSm, color = if ((g.home == u.id) == (g.hs > g.aws)) P.good else P.bad)
                    else Text("${(win * 100).toInt()}%", style = T.numSm.copy(fontSize = 15.sp), color = if (win >= 0.5) P.good else P.warn)
                }
            }
            Text("Right column: our chance to win each game.", style = T.small, color = P.sub, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 6.dp))
        }
        if (pv.reports.containsKey(u.id)) PreviewTeamCopy(pv.reports[u.id], showScouting = pr.nat > 5)
        else pv.odds[u.id]?.let { od -> ScoutingReport(vm, lg, u, od.lo, od.hi) }
        if (!pv.reports.containsKey(u.id)) {
            Section("The bottom line")
            Panel { Text(remember(u.id, lg.season) { com.nh.hoopscoach.game.Takes.collegeBottom(lg, pv, u) }, style = bodyCopy, color = P.ink) }
        }
    }
}

// ---------- 16: coaches ----------

private fun LazyListScope.coaches(vm: GameViewModel, lg: League, pv: Preview) {
    item {
        Deck("The best in the business, the new hires and the men who need a big year.")
        Section("Top 10 coaches")
        GroupList(lg.coaches.filter { it.teamId >= 0 }.sortedByDescending { it.rating }.take(10).withIndex().toList()) { (i, c) ->
            val t = lg.team(c.teamId)
            ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }, modifier = if (c.isUser) Modifier.background(P.accentSoft) else Modifier) {
                Text("${i + 1}", style = T.numSm, color = P.accent, modifier = Modifier.width(30.dp))
                CoachBadge(c.first, c.last, 34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = T.bodyB, color = P.ink)
                    Text("${t.school} · ${c.w}-${c.l} career${if (c.titles > 0) " · ${c.titles} title${if (c.titles > 1) "s" else ""}" else ""}", style = T.small, color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Ring(c.rating, 36.dp, textSize = 13.sp)
            }
        }
        val hires = lg.teams.filter { it.id != lg.userTeamId && Previews.newCoach(lg, it) }.sortedByDescending { it.prestige }.take(6)
        if (hires.isNotEmpty()) {
            Section("New faces")
            GroupList(hires) { t ->
                val c = lg.coachOf(t)
                ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                    TeamBadge(t, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${c.name}, ${t.school}", style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Picked ${Previews.ordinal(pv.proj.getValue(t.id).confRank)} in the ${lg.conf(t.confId).abbr} in year one", style = T.small, color = P.sub)
                    }
                    Tag("NEW", P.accent)
                }
            }
        }
        if (pv.hotSeat.isNotEmpty()) {
            Section("On the hot seat")
            GroupList(pv.hotSeat.map { lg.team(it) }) { t ->
                val c = lg.coachOf(t)
                val last = t.history.lastOrNull()
                ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                    TeamBadge(t, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${c.name}, ${t.school}", style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (last != null) Text("${last.w}-${last.l} and ${last.result.lowercase()} last season · NCAA ${odd(odds(pv, t).ncaa)}", style = T.small, color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Tag("HOT SEAT", P.bad)
                }
            }
        }
        val me = lg.userCoach
        Section("Your coach")
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoachBadge(me.first, me.last, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(me.name, style = T.head, color = P.ink)
                    Text("${me.w}-${me.l} career · ${me.tourneys} NCAA ${if (me.tourneys == 1) "trip" else "trips"}", style = T.small, color = P.sub)
                }
                Ring(me.rating, 44.dp)
            }
            if (!lg.playerMode) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("JOB SECURITY", style = T.label, color = P.sub, modifier = Modifier.width(110.dp))
                    GrowBar(me.security / 100f, Modifier.weight(1f), when { me.security >= 60 -> P.good; me.security >= 35 -> P.warn; else -> P.bad }, 8.dp)
                    Text("${me.security}", style = T.numSm.copy(fontSize = 16.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                }
            }
        }
        lg.teams.getOrNull(pv.cotyTeam)?.let { t ->
            Text("Our Coach of the Year pick: ${lg.coachOf(t).name}, ${t.school}.", style = T.small, color = P.accent, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 8.dp))
        }
    }
}

// ---------- 17: games to watch ----------

private fun LazyListScope.gamesToWatch(vm: GameViewModel, lg: League, pv: Preview) {
    item {
        Deck("Early-season tournaments and the regular-season games worth staying up for.")
        if (lg.events.isNotEmpty()) {
            Section("Early-season tournaments")
            GroupList(lg.events) { ev ->
                val field = ev.teams.map { lg.team(it) }.sortedBy { pv.proj.getValue(it.id).nat }
                val winner = ev.placement.firstOrNull()?.let { lg.team(it) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ev.name, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                        if (winner != null) Tag("WON BY ${winner.abbr}", P.good) else Tag("PICK: ${field.first().abbr}", P.gold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { field.forEach { TeamBadge(it, 26.dp) } }
                }
            }
        }
        val games = pv.marquee.mapNotNull { id -> lg.games.firstOrNull { it.id == id } }
        if (games.isNotEmpty()) {
            Section("Circle these games")
            GroupList(games) { g ->
                val h = lg.team(g.home)
                val a = lg.team(g.away)
                val riv = lg.rivalry(g)
                val homeWin = com.nh.hoopscoach.game.Rankings.winProbFor(lg, g, h.id)
                ListRow(onClick = if (g.played) ({ vm.push(Route.Box(g.id)) }) else null) {
                    Text("G${g.day}", style = T.numSm.copy(fontSize = 15.sp), color = P.sub, modifier = Modifier.width(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${a.school} ${if (g.neutral) "vs" else "at"} ${h.school}", style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(riv?.let { if (it.name.isEmpty()) "Rivalry game" else "Rivalry · ${it.name}" } ?: "No. ${pv.proj.getValue(a.id).nat} vs No. ${pv.proj.getValue(h.id).nat}", style = T.small, color = if (riv != null) P.bad else P.sub)
                        if (!g.played) Text("Our pick: ${if (homeWin >= 0.5) h.abbr else a.abbr} (${(maxOf(homeWin, 1 - homeWin) * 100).toInt()}%)", style = T.small.copy(fontSize = 12.sp), color = P.accent)
                    }
                    if (g.played) Text("${g.aws}-${g.hs}", style = T.numSm.copy(fontSize = 15.sp), color = P.ink)
                    else Row { TeamBadge(a, 22.dp); Spacer(Modifier.width(4.dp)); TeamBadge(h, 22.dp) }
                }
            }
        }
    }
}

// ---------- 18: predictions ----------

private fun LazyListScope.predictions(vm: GameViewModel, lg: League, pv: Preview) {
    previewTracker(lg, com.nh.hoopscoach.game.PreviewTracker.college(lg, pv))
    item {
        Section("Final Four")
        Panel(padding = PaddingValues(vertical = 14.dp, horizontal = 6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                pv.finalFour.forEachIndexed { i, id ->
                    val t = lg.team(id)
                    Column(Modifier.weight(1f).clickable { vm.push(Route.TeamPage(id)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        TeamBadge(t, 46.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(t.abbr, style = T.bodyB, color = P.ink)
                        Text(odd(odds(pv, t).f4), style = T.small, color = P.sub)
                        if (i == 0) Tag("CHAMPION", P.gold) else Text(" ", style = T.label)
                    }
                }
            }
        }
        Text("Under each team: its chance to reach the Final Four.", style = T.small, color = P.sub, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 6.dp))
        val rk = ranked(lg, pv)
        if (rk.size >= 4) {
            Section("Regional No. 1 seeds")
            Panel(padding = PaddingValues(12.dp)) {
                val regions = listOf("East", "South", "Midwest", "West")
                regions.forEachIndexed { i, reg ->
                    val t = rk[i]
                    val o = odds(pv, t)
                    val pr = pv.proj.getValue(t.id)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.push(Route.TeamPage(t.id)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(reg.uppercase(), style = T.label.copy(fontSize = 10.sp), color = P.accent, modifier = Modifier.width(66.dp))
                        TeamBadge(t, 26.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${t.school} (No. 1 seed)", style = T.bodyB, color = P.ink)
                            Text("Proj. ${pr.w}-${pr.l} · Title ${odd(o.title)} · Final Four ${odd(o.f4)}", style = T.small, color = P.sub)
                        }
                        Chevron()
                    }
                    if (i < 3) Spacer(Modifier.height(4.dp))
                }
            }
        }
        Section("Long shots")
        GroupList(listOf("Cinderella" to lg.team(pv.cinderella), "Sleeper" to lg.team(pv.sleeper))) { (label, t) ->
            ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }) {
                Text(label.uppercase(), style = T.label, color = P.accent, modifier = Modifier.width(92.dp))
                TeamBadge(t, 28.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.school, style = T.bodyB, color = P.ink)
                    Text(
                        if (label == "Cinderella") "Mid-major path to a deep March run · No. ${pv.proj.getValue(t.id).nat}"
                        else "Quietly built for a top-25 leap · No. ${pv.proj.getValue(t.id).nat}",
                        style = T.small, color = P.sub,
                    )
                }
            }
        }
        val bubblePool = lg.teams.filter { odds(pv, it).ncaa in 0.28..0.68 }.sortedByDescending { odds(pv, it).ncaa }
        val last4In = bubblePool.filter { odds(pv, it).ncaa >= 0.50 }.takeLast(4).ifEmpty { bubblePool.take(4) }
        val first4Out = bubblePool.filter { odds(pv, it).ncaa < 0.50 }.take(4)
        if (last4In.isNotEmpty() || first4Out.isNotEmpty()) {
            Section("Bubble watch")
            Panel {
                if (last4In.isNotEmpty()) {
                    Text("LAST FOUR IN", style = T.label, color = P.good)
                    Spacer(Modifier.height(4.dp))
                    last4In.forEach { t ->
                        val o = odds(pv, t)
                        val pr = pv.proj.getValue(t.id)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { vm.push(Route.TeamPage(t.id)) }, verticalAlignment = Alignment.CenterVertically) {
                            TeamBadge(t, 22.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(t.school, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                            Text("${pr.w}-${pr.l} · ${odd(o.ncaa)} bid", style = T.small, color = P.sub)
                        }
                    }
                }
                if (first4Out.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("FIRST FOUR OUT", style = T.label, color = P.warn)
                    Spacer(Modifier.height(4.dp))
                    first4Out.forEach { t ->
                        val o = odds(pv, t)
                        val pr = pv.proj.getValue(t.id)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { vm.push(Route.TeamPage(t.id)) }, verticalAlignment = Alignment.CenterVertically) {
                            TeamBadge(t, 22.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(t.school, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
                            Text("${pr.w}-${pr.l} · ${odd(o.ncaa)} bid", style = T.small, color = P.sub)
                        }
                    }
                }
                Text("Teams on the cut line in our 400 season simulations.", style = T.small.copy(fontSize = 11.sp), color = P.sub, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Section("Conference champions")
        Panel(padding = PaddingValues(12.dp)) {
            lg.confs.sortedBy { it.tier }.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    pair.forEach { c ->
                        val pick = c.teamIds.map { lg.team(it) }.minBy { pv.proj.getValue(it.id).confRank }
                        Row(Modifier.weight(1f).clickable { vm.push(Route.TeamPage(pick.id)) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(c.abbr, style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.width(52.dp), maxLines = 1)
                            TeamBadge(pick, 22.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(pick.abbr, style = T.bodyB, color = if (pick.id == lg.userTeamId) P.accent else P.ink, modifier = Modifier.weight(1f), maxLines = 1)
                            Text(odd(odds(pv, pick).conf), style = T.small.copy(fontSize = 12.sp), color = P.sub)
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (pv.bids.isNotEmpty()) {
            Section("Projected tournament bids")
            Panel(padding = PaddingValues(12.dp)) {
                val confBids = lg.confs.map { it to (pv.bids[it.id] ?: 0.0) }.filter { it.second >= 1.0 }.sortedByDescending { it.second }.take(8)
                confBids.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        pair.forEach { (c, bids) ->
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text(c.abbr, style = T.bodyB, color = P.ink, modifier = Modifier.width(60.dp))
                                Text("%.1f bids".format(bids), style = T.small, color = P.sub)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        val aa = players(lg, pv.allAmerica)
        val awards = listOfNotNull(
            (pv.poy.firstOrNull()?.let { lg.playerOrNull(it.pid) }?.takeIf { it.teamId >= 0 } ?: aa.firstOrNull())?.let { "Player of the Year" to "${it.name}, ${lg.team(it.teamId).school}" },
            players(lg, pv.freshmen).firstOrNull()?.let { "Freshman of the Year" to "${it.name}, ${lg.team(it.teamId).school}" },
            lg.playerOrNull(pv.dpoy)?.takeIf { it.teamId >= 0 }?.let { "Defensive POY" to "${it.name}, ${lg.team(it.teamId).school}" },
            lg.teams.getOrNull(pv.cotyTeam)?.let { "Coach of the Year" to "${lg.coachOf(it).name}, ${it.school}" },
        )
        Section("Award picks")
        GroupList(awards) { (k, v) ->
            ListRow {
                Text(k, style = T.small, color = P.accent, modifier = Modifier.width(120.dp))
                Text(v, style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f))
            }
        }
        if (pv.bold.isNotEmpty()) BoldPredictions(pv.bold, pv.graded, pv.outcomes)
        Text("See you in March.", style = T.title.copy(fontSize = 26.sp, lineHeight = 28.sp), color = P.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
    }
}

/** Today card: the new issue is out. */
@Composable
fun PreviewCard(vm: GameViewModel, lg: League) {
    val pv = lg.preview?.takeIf { it.season == lg.season } ?: return
    if (lg.user.gp >= 8) return
    val u = lg.user
    val pr = pv.proj[u.id] ?: return
    val top = topTeam(lg, pv)
    val o = pv.odds[u.id]
    Section("Season preview")
    Panel(color = P.hero, onClick = { vm.push(Route.Preview) }) {
        Text("THE ${pv.season} PRESEASON ISSUE · ${pages(lg, pv).size} PAGES", style = T.label, color = P.onHero.copy(alpha = 0.8f))
        Text("${u.school.uppercase()} PICKED ${Previews.ordinal(pr.confRank).uppercase()} IN THE ${lg.conf(u.confId).abbr}", style = T.title.copy(fontSize = 26.sp, lineHeight = 28.sp), color = P.onHero)
        Spacer(Modifier.height(4.dp))
        Text(
            "No. ${pr.nat} nationally, projected ${pr.w}-${pr.l}" + (o?.let { ", NCAA odds ${odd(it.ncaa)}" } ?: "") +
                ". ${top.school} is the preseason No. 1. Plus storylines, title odds, every conference and our Final Four.",
            style = T.small, color = P.onHero.copy(alpha = 0.9f),
        )
        Spacer(Modifier.height(8.dp))
        Text("Read the issue →", style = T.bodyB, color = P.onHero)
    }
}
