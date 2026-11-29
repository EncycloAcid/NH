package com.nh.hoopscoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nh.hoopscoach.game.Combine
import com.nh.hoopscoach.game.CombineResult
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.NbaRivalries
import com.nh.hoopscoach.game.Rival
import com.nh.hoopscoach.game.Road
import com.nh.hoopscoach.game.RivalStory
import com.nh.hoopscoach.game.Rivalry
import com.nh.hoopscoach.game.RivalryHeat
import com.nh.hoopscoach.game.RivalryMeeting
import com.nh.hoopscoach.game.StatLine

// ---------- shared bits ----------

@Composable
internal fun heatColor(h: Int): Color = when { h >= 12 -> P.bad; h >= 7 -> P.warn; h >= 3 -> P.gold; else -> P.faint }

/** A five-segment heat gauge with its label. */
@Composable
internal fun HeatGauge(h: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val lit = when { h >= 16 -> 5; h >= 12 -> 4; h >= 7 -> 3; h >= 3 -> 2; h >= 1 -> 1; else -> 0 }
        for (i in 0 until 5) {
            Box(Modifier.padding(end = 2.dp).width(10.dp).height(8.dp).clip(RoundedCornerShape(2.dp))
                .background(if (i < lit) heatColor(h) else P.line))
        }
        Spacer(Modifier.width(6.dp))
        Text(RivalryHeat.label(h).uppercase(), style = T.label.copy(fontSize = 10.sp), color = heatColor(h))
    }
}

private fun short(lg: League, id: Int) = NbaRivalries.short(lg, lg.team(id))

private fun seriesText(lg: League, r: Rivalry): String = when {
    r.aWins + r.bWins == 0 -> "No meetings yet"
    r.aWins == r.bWins -> "Series tied ${r.aWins}-${r.bWins}"
    r.aWins > r.bWins -> "${short(lg, r.a)} lead ${r.aWins}-${r.bWins}"
    else -> "${short(lg, r.b)} lead ${r.bWins}-${r.aWins}"
}

private fun meetingText(lg: League, m: RivalryMeeting) =
    "${short(lg, m.winner)} ${m.ws}-${m.ls}" + (if (m.ot > 0) " (OT)" else "")

// ---------- the hub ----------

/** Every rivalry in the league: yours first, then by how hot they run. */
@Composable
fun RivalriesScreen(vm: GameViewModel, lg: League) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    if (lg.pro) runCatching { NbaRivalries.ensure(lg) }
    val user = lg.userTeamId
    val mine = lg.rivals.filter { it.involves(user) }
    var tab by remember { mutableIntStateOf(if (mine.isEmpty()) 1 else 0) }
    val list = (if (tab == 0) mine else lg.rivals).sortedWith(
        compareByDescending<Rivalry> { RivalryHeat.of(lg, it) }.thenByDescending { it.aWins + it.bWins })
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BackBar("Rivalries", "${lg.rivals.size} in the ${if (lg.pro) "league" else "country"} · heat, series and every meeting", onBack = { vm.back() })
            Segmented(listOf("Yours", "All"), tab, { tab = it })
            Spacer(Modifier.height(8.dp))
        }
        if (list.isEmpty()) item { Empty(if (tab == 0) "Your team has no rivals yet. Close games and playoff meetings make them." else "No rivalries yet.") }
        else item {
            GroupList(list) { r -> RivalryRow(vm, lg, r) }
        }
        item {
            Text("Heat rises with close games, overtime, playoff meetings, blowouts and the series changing hands. A season apart cools it.",
                style = T.small, color = P.faint, modifier = Modifier.padding(horizontal = Gutter + 4.dp, vertical = 12.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RivalryRow(vm: GameViewModel, lg: League, r: Rivalry) {
    val h = RivalryHeat.of(lg, r)
    val last = r.meetings.lastOrNull()
    val next = lg.games.filter { !it.played && it.involves(r.a) && it.involves(r.b) }.minByOrNull { it.day }
    ListRow(onClick = { vm.push(Route.RivalryDetail(r.a, r.b)) }) {
        TeamBadge(lg.team(r.a), 30.dp)
        Spacer(Modifier.width(4.dp))
        TeamBadge(lg.team(r.b), 30.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(NbaRivalries.title(lg, r), style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(seriesText(lg, r) + (if (r.streak >= 2) " · ${short(lg, r.streakTeam)} won ${r.streak} straight" else ""),
                style = T.small, color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(last?.let { "Last: ${meetingText(lg, it)}" }, next?.let { "Next: day ${it.day}" }).joinToString(" · ").ifEmpty { "No meeting yet" },
                style = T.small, color = P.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        HeatGauge(h)
    }
}

// ---------- one rivalry ----------

@Composable
fun RivalryDetailScreen(vm: GameViewModel, lg: League, a: Int, b: Int) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val r = lg.rivalry(a, b) ?: run { vm.back(); return }
    val ta = lg.team(r.a); val tb = lg.team(r.b)
    val h = RivalryHeat.of(lg, r)
    val next = lg.games.filter { !it.played && it.involves(r.a) && it.involves(r.b) }.minByOrNull { it.day }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BackBar(NbaRivalries.title(lg, r), "${short(lg, r.a)} vs. ${short(lg, r.b)}", onBack = { vm.back() })
            Panel(color = P.hero) {
                Text("ALL-TIME SERIES", style = T.label, color = P.onHero.copy(alpha = 0.8f))
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TeamBadge(ta, 52.dp)
                        Text(ta.abbr, style = T.label, color = P.onHero.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
                    }
                    Text("${r.aWins}", style = T.hero.copy(fontSize = 44.sp, lineHeight = 44.sp), color = P.onHero)
                    Text("–", style = T.h2, color = P.onHero.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 10.dp))
                    Text("${r.bWins}", style = T.hero.copy(fontSize = 44.sp, lineHeight = 44.sp), color = P.onHero)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TeamBadge(tb, 52.dp)
                        Text(tb.abbr, style = T.label, color = P.onHero.copy(alpha = 0.85f), modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    listOfNotNull(
                        if (r.streak >= 1 && r.streakTeam >= 0) "${short(lg, r.streakTeam)} ${if (r.streak == 1) "won the last meeting" else "have won ${r.streak} straight"}" else null,
                        if (r.lastWinner >= 0) "last margin ${r.lastMargin}" else null,
                    ).joinToString(" · ").ifEmpty { "They haven't met yet in this save." },
                    style = T.small, color = P.onHero.copy(alpha = 0.9f),
                )
            }
            Section("Heat")
            Panel {
                HeatGauge(h)
                Text(when {
                    h >= 12 -> "Bitter. Nobody shakes hands after this one."
                    h >= 7 -> "Heated. The crowd knows the date by heart."
                    h >= 3 -> "Warm. It matters, and both locker rooms know it."
                    else -> "Cold right now. One close game would change that."
                }, style = T.small, color = P.sub, modifier = Modifier.padding(top = 6.dp))
            }
            Section("State of the rivalry")
            Panel { AiWritten(vm, lg, com.nh.hoopscoach.game.AiDesk.rivalryState(lg, r)) }
        }
        if (next != null) item {
            Section("Next meeting")
            Panel(onClick = { vm.push(Route.Box(next.id)) }) {
                Text("${lg.team(next.away).name} at ${lg.team(next.home).name} · day ${next.day}" + (if (next.label.isNotEmpty()) " · ${next.label}" else ""),
                    style = T.bodyB, color = P.ink)
            }
            if (next.involves(lg.userTeamId) && lg.road == null) Column(Modifier.padding(horizontal = Gutter, vertical = 8.dp)) { RivalryMindPanel(vm, lg, next) }
        }
        item {
            Section("Meetings")
            if (r.meetings.isEmpty()) Empty("No meetings logged yet. Every game from here on goes in the book.", icon = null)
            else GroupList(r.meetings.reversed()) { m ->
                val playable = m.season == lg.season && lg.games.any { it.id == m.gameId && it.played }
                ListRow(onClick = if (playable) ({ vm.push(Route.Box(m.gameId)) }) else null) {
                    Column(Modifier.weight(1f)) {
                        Text(meetingText(lg, m), style = T.bodyB, color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${m.season} · day ${m.day}" + (if (m.label.isNotEmpty()) " · ${m.label}" else ""), style = T.small, color = P.faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (m.playoff) Tag("POSTSEASON", P.gold)
                }
            }
        }
        item {
            val bigA = RivalryHeat.biggestWins(r, r.a)
            val bigB = RivalryHeat.biggestWins(r, r.b)
            if (bigA.isNotEmpty() || bigB.isNotEmpty()) {
                Section("Biggest wins")
                Panel {
                    for ((t, list) in listOf(r.a to bigA, r.b to bigB)) {
                        if (list.isEmpty()) continue
                        Text(short(lg, t).uppercase(), style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.padding(top = 4.dp))
                        list.forEach { m -> Text("by ${m.ws - m.ls} · ${m.ws}-${m.ls} · ${m.season}", style = T.small, color = P.ink) }
                    }
                }
            }
        }
        item {
            // This season's top performers in the series, from the box scores.
            val tot = HashMap<Int, StatLine>()
            for (g in lg.games) {
                if (!g.played || !g.involves(r.a) || !g.involves(r.b)) continue
                val box = g.box ?: continue
                for (line in box.home + box.away) tot.getOrPut(line.pid) { StatLine() }.add(line.s)
            }
            val top = tot.entries.filter { it.value.gp > 0 || it.value.pts > 0 }.sortedByDescending { it.value.pts }.take(5)
            if (top.isNotEmpty()) {
                Section("Top performers this season")
                GroupList(top) { (pid, s) ->
                    val p = lg.anyPlayer(pid)
                    ListRow(onClick = p?.let { { vm.openPlayer(it.id) } }) {
                        Text(p?.name ?: "—", style = T.bodyB, color = P.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${s.pts} pts · ${s.reb} reb · ${s.ast} ast", style = T.small, color = P.sub)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------- the player's rival ----------

/** Today: the trash talk waiting on your answer, the next duel, or the last verdict. */
@Composable
fun RivalTodayCard(vm: GameViewModel, lg: League) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val r = lg.road ?: return
    if (r.ended || r.rivalId < 0) return
    val rv = Rival.player(lg) ?: return
    val talk = RivalStory.pending(lg)
    if (talk != null) {
        Section("The Rivalry", action = "Rivalry page", onAction = { vm.push(Route.RivalPage) })
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("TRASH TALK", P.bad, filled = true)
                Spacer(Modifier.width(8.dp))
                Text("@${rv.name.replace(" ", "").lowercase()}", style = T.small, color = P.sub)
            }
            AiWritten(vm, lg, com.nh.hoopscoach.game.AiDesk.jab(lg, talk.first.id, "\"${talk.second}\""), Modifier.padding(top = 8.dp))
            Text("How do you answer before tip-off?", style = T.small, color = P.sub, modifier = Modifier.padding(top = 8.dp))
            RivalStory.ANSWERS.forEachIndexed { i, a ->
                Spacer(Modifier.height(6.dp))
                SmallButton(a, Modifier.fillMaxWidth(), primary = i == 0) { vm.act { RivalStory.answer(it, i) } }
                Text(RivalStory.ANSWER_EFFECTS[i], style = T.small.copy(fontSize = 11.sp), color = P.faint)
            }
        }
        return
    }
    val last = r.duels.lastOrNull()
    val lastGame = last?.let { d -> lg.games.firstOrNull { it.id == d.gameId && it.played && d.season == lg.season } }
    if (last != null && lastGame != null && lg.day - lastGame.day in 0..2) {
        Section("The Rivalry", action = "Rivalry page", onAction = { vm.push(Route.RivalPage) })
        Panel(color = if (last.won) P.hero else P.surface, onClick = { vm.push(Route.RivalPage) }) {
            val fg = if (last.won) P.onHero else P.ink
            Text("DUEL VERDICT", style = T.label, color = if (last.won) P.onHero.copy(alpha = 0.8f) else P.bad)
            Text("You ${last.me}, ${rv.last} ${last.him} · ${if (last.won) "W" else "L"}", style = T.h2, color = fg, modifier = Modifier.padding(top = 4.dp))
            val (w, l) = Rival.record(lg)
            Text("Head to head: $w-$l · ${RivalStory.verdict(lg)}", style = T.small, color = if (last.won) P.onHero.copy(alpha = 0.9f) else P.sub, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    val next = Rival.nextDuel(lg)
    if (next != null && next.day - lg.day in 0..3) {
        Section("The Rivalry", action = "Rivalry page", onAction = { vm.push(Route.RivalPage) })
        Panel(onClick = { vm.push(Route.RivalPage) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("NEXT DUEL", P.bad)
                Spacer(Modifier.width(8.dp))
                HeatGauge(RivalStory.heat(lg))
            }
            Text(if (next.day == lg.day) "Tonight: you against ${rv.name}." else "In ${next.day - lg.day} ${if (next.day - lg.day == 1) "day" else "days"}: you against ${rv.name}.",
                style = T.bodyB, color = P.ink, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun SideHead(label: String, accent: Boolean) {
    Text(label, style = T.label.copy(fontSize = 9.sp), color = if (accent) P.accent else P.faint, modifier = Modifier.width(96.dp), textAlign = TextAlign.End)
}

@Composable
private fun DuelRow(label: String, mine: String, his: String, lead: Double) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, color = P.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(mine, style = T.bodyB.copy(fontSize = 14.sp), color = if (lead > 0) P.good else P.ink, modifier = Modifier.width(96.dp), textAlign = TextAlign.End, maxLines = 1)
        Text(his, style = T.bodyB.copy(fontSize = 14.sp), color = if (lead < 0) P.bad else P.sub, modifier = Modifier.width(96.dp), textAlign = TextAlign.End, maxLines = 1)
    }
}

/** The Rivalry page: you and your rival, face to face, over a whole career. */
@Composable
fun RivalPageScreen(vm: GameViewModel, lg: League) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val r = lg.road ?: run { vm.back(); return }
    val h = lg.hero ?: run { vm.back(); return }
    val rv = Rival.player(lg) ?: run { vm.back(); return }
    val (me, him) = RivalStory.sides(lg) ?: run { vm.back(); return }
    val edge = RivalStory.edge(lg)
    val mine = remember(vm.rev, lg) { r.combine }
    val hisCombine = remember(vm.rev, lg) { runCatching { RivalStory.combine(lg) }.getOrNull() }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            BackBar("The Rivalry", "${h.name} vs. ${rv.name}", onBack = { vm.back() })
            Panel(color = P.hero) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlayerJersey(h, lg.teams.getOrNull(if (h.teamId >= 0) h.teamId else h.lastTeam), 72.dp)
                        Text(h.name, style = T.bodyB, color = P.onHero, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text("YOU", style = T.label.copy(fontSize = 10.sp), color = P.onHero.copy(alpha = 0.8f))
                    }
                    Text("VS", style = T.h2, color = P.onHero.copy(alpha = 0.7f))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlayerJersey(rv, lg.teams.getOrNull(if (rv.teamId >= 0) rv.teamId else rv.lastTeam), 72.dp)
                        Text(rv.name, style = T.bodyB, color = P.onHero, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text("RIVAL", style = T.label.copy(fontSize = 10.sp), color = P.onHero.copy(alpha = 0.8f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text("${me.duelWins}–${him.duelWins}", style = T.hero.copy(fontSize = 40.sp, lineHeight = 40.sp), color = P.onHero)
                }
                Text("HEAD TO HEAD", style = T.label.copy(fontSize = 10.sp), color = P.onHero.copy(alpha = 0.8f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Section("Legacy edge")
            Panel {
                Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(P.bad.copy(alpha = 0.35f))) {
                    Box(Modifier.fillMaxHeight().weight(edge.toFloat().coerceIn(0.02f, 0.98f)).background(P.good))
                    Box(Modifier.fillMaxHeight().weight((1 - edge).toFloat().coerceIn(0.02f, 0.98f)))
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(h.last.uppercase(), style = T.label.copy(fontSize = 10.sp), color = P.good, modifier = Modifier.weight(1f))
                    Text(rv.last.uppercase(), style = T.label.copy(fontSize = 10.sp), color = P.bad)
                }
                Text(RivalStory.verdict(lg), style = T.bodyB, color = P.ink, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Between you: ", style = T.small, color = P.sub)
                    HeatGauge(RivalStory.heat(lg))
                }
                Text("Rings, MVPs, All-Star nods, playoff series and the head-to-head all count.", style = T.small, color = P.faint, modifier = Modifier.padding(top = 6.dp))
            }
            Section("State of the rivalry")
            Panel { AiWritten(vm, lg, com.nh.hoopscoach.game.AiDesk.rivalPage(lg)) }
        }
        item { RivalTodayCard(vm, lg) }
        item {
            Section("Career, side by side")
            Panel {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text("", modifier = Modifier.weight(1f))
                    SideHead("YOU", true); SideHead(rv.last.uppercase(), false)
                }
                DuelRow("Draft", if (me.pick > 0) "No. ${me.pick}" else "—", if (him.pick > 0) "No. ${him.pick}" else "—",
                    if (me.pick > 0 && him.pick > 0) (him.pick - me.pick).toDouble() else 0.0)
                DuelRow("Seasons", "${me.seasons}", "${him.seasons}", 0.0)
                DuelRow("Points", "%,d".format(me.pts), "%,d".format(him.pts), (me.pts - him.pts).toDouble())
                DuelRow("PPG", "%.1f".format(me.ppg), "%.1f".format(him.ppg), me.ppg - him.ppg)
                DuelRow("RPG · APG", "%.1f · %.1f".format(me.rpg, me.apg), "%.1f · %.1f".format(him.rpg, him.apg), 0.0)
                DuelRow("All-Star", "${me.allStars}", "${him.allStars}", (me.allStars - him.allStars).toDouble())
                DuelRow("MVP", "${me.mvps}", "${him.mvps}", (me.mvps - him.mvps).toDouble())
                DuelRow("Rings", "${me.rings}", "${him.rings}", (me.rings - him.rings).toDouble())
                DuelRow("Playoff series", "${me.seriesWins}", "${him.seriesWins}", (me.seriesWins - him.seriesWins).toDouble())
                DuelRow("Followers", Road.count(r.followers), "—", 0.0)
                RivalStory.mixNote(lg).takeIf { it.isNotEmpty() }?.let { Text(it, style = T.small, color = P.faint, modifier = Modifier.padding(top = 6.dp)) }
            }
        }
        if (mine != null && hisCombine != null) item {
            Section("The combine")
            Panel {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text("", modifier = Modifier.weight(1f))
                    SideHead("YOU", true); SideHead(rv.last.uppercase(), false)
                }
                CombineRows(mine, hisCombine)
            }
        }
        item {
            Section("Duel log")
            if (r.duels.isEmpty()) Empty("No duels yet. The first one's on the schedule somewhere.", icon = null)
            else GroupList(r.duels.reversed()) { d ->
                val playable = d.season == lg.season && lg.games.any { it.id == d.gameId && it.played }
                ListRow(onClick = if (playable) ({ vm.push(Route.Box(d.gameId)) }) else null) {
                    Column(Modifier.weight(1f)) {
                        Text("You ${d.me} · ${rv.last} ${d.him}", style = T.bodyB, color = P.ink)
                        Text("${d.season} · vs. ${lg.teams.getOrNull(d.opp)?.let { NbaRivalries.short(lg, it) } ?: "—"}", style = T.small, color = P.faint)
                    }
                    Tag(if (d.won) "W" else "L", if (d.won) P.good else P.bad, filled = true)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CombineRows(a: CombineResult, b: CombineResult) {
    DuelRow("Height", Combine.feet(a.height), Combine.feet(b.height), a.height - b.height)
    DuelRow("Wingspan", Combine.feet(a.wingspan), Combine.feet(b.wingspan), a.wingspan - b.wingspan)
    DuelRow("Vertical", "${Combine.f1(a.vert)}\"", "${Combine.f1(b.vert)}\"", a.vert - b.vert)
    DuelRow("Lane agility", Combine.f2(a.lane), Combine.f2(b.lane), b.lane - a.lane)
    DuelRow("Sprint", Combine.f2(a.sprint), Combine.f2(b.sprint), b.sprint - a.sprint)
    DuelRow("Spot-up", "${a.spotUp}/25", "${b.spotUp}/25", (a.spotUp - b.spotUp).toDouble())
}
