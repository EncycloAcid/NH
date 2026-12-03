package com.nh.hoopscoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.Mood
import com.nh.hoopscoach.game.Morale
import com.nh.hoopscoach.game.Player
import com.nh.hoopscoach.game.Rankings
import com.nh.hoopscoach.game.Ratings
import com.nh.hoopscoach.game.Redshirts
import com.nh.hoopscoach.game.Schedule
import com.nh.hoopscoach.game.Season
import com.nh.hoopscoach.game.Tactics
import com.nh.hoopscoach.game.Team

/**
 * Full-width PC broadcast team hero banner with 4 horizontal KPI stat tiles.
 * Used on the Desktop Today Command Dashboard.
 */
@Composable
fun DesktopTodayHeroBanner(vm: GameViewModel, lg: League) {
    val u = lg.user
    val conf = lg.conf(u.confId)
    val standings = Season.standings(lg, u.confId)
    val confPos = standings.indexOfFirst { it.id == u.id } + 1
    val ovr = Tactics.teamRating(lg, u)
    val off = Tactics.teamRating(lg, u) { Ratings.offense(it) }
    val def = Tactics.teamRating(lg, u) { Ratings.defense(it) }

    val shape = RoundedCornerShape(14.dp)
    val bannerBg = Brush.horizontalGradient(
        listOf(
            mix(P.surface, P.accent, if (P.dark) 0.34f else 0.16f),
            mix(P.surface, P.hero, if (P.dark) 0.14f else 0.05f),
            P.surface,
        ),
    )
    val borderBrush = Brush.verticalGradient(
        listOf(P.accent.copy(alpha = if (P.dark) 0.45f else 0.3f), P.line),
    )

    Column(
        Modifier.padding(horizontal = Gutter, vertical = 12.dp).fillMaxWidth()
            .clip(shape)
            .background(bannerBg)
            .border(1.dp, borderBrush, shape),
    ) {
        // Vibrant team-color broadcast header bar
        Box(
            Modifier.fillMaxWidth().height(3.dp).background(
                Brush.horizontalGradient(listOf(P.accent, mix(P.accent, Color.White, 0.25f), P.accent.copy(alpha = 0.15f))),
            ),
        )
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(66.dp).clip(RoundedCornerShape(16.dp))
                        .background(P.bg.copy(alpha = if (P.dark) 0.55f else 0.65f))
                        .border(1.5.dp, P.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .hoverClick({ vm.push(Route.TeamPage(u.id)) }),
                    contentAlignment = Alignment.Center,
                ) {
                    TeamBadge(u, 54.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${lg.season} · ${conf.name.uppercase()} · GAME ${(u.gp + 1).coerceAtMost(Schedule.REG_DAYS)} OF ${Schedule.REG_DAYS}",
                        style = T.label.copy(fontSize = 10.5.sp, letterSpacing = 1.3.sp),
                        color = P.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(u.school.uppercase(), style = T.title.copy(fontSize = 34.sp, lineHeight = 36.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${u.mascot} · Coach ${lg.coachOf(u).name}",
                        style = T.small,
                        color = P.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallButton("Calendar") { vm.push(Route.Calendar) }
                    SmallButton("Help") { vm.push(Route.Help("")) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DesktopKpiTile(
                    label = "RECORD",
                    value = u.record,
                    sub = if (u.gp > 0) "${(u.winPct * 100).toInt()}% win rate" else "Season opener ahead",
                    stripe = P.accent,
                    modifier = Modifier.weight(1f),
                )
                DesktopKpiTile(
                    label = conf.abbr.uppercase(),
                    value = u.confRecord,
                    sub = if (confPos > 0) "${ordinal(confPos)} of ${standings.size} in ${conf.abbr}" else conf.name,
                    stripe = P.good,
                    modifier = Modifier.weight(1f),
                )
                DesktopKpiTile(
                    label = "RANKING",
                    value = if (u.ap in 1..25) "AP #${u.ap}" else "NR",
                    sub = if (u.gp > 0) "NET #${u.net} · Power #${Rankings.powerRank(lg, u)}" else "Polls update weekly",
                    accentValue = u.ap in 1..25,
                    stripe = if (u.ap in 1..25) P.gold else P.line,
                    modifier = Modifier.weight(1f),
                )
                DesktopKpiTile(
                    label = "TEAM RATING",
                    value = "$ovr OVR",
                    sub = "$off OFF · $def DEF",
                    accentValue = ovr >= 82,
                    stripe = tier(ovr),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DesktopKpiTile(
    label: String,
    value: String,
    sub: String,
    accentValue: Boolean = false,
    stripe: Color = P.accent,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.clip(shape)
            .background(P.bg.copy(alpha = if (P.dark) 0.65f else 0.78f))
            .border(1.dp, P.line, shape),
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(stripe.copy(alpha = 0.85f)))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = T.label.copy(fontSize = 9.5.sp, letterSpacing = 1.1.sp), color = P.faint, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(value, style = T.num.copy(fontSize = 24.sp), color = if (accentValue) P.accent else P.ink, maxLines = 1)
            Text(sub, style = T.small.copy(fontSize = 11.5.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Sortable PC Basketball Roster Data Table: replaces stacked mobile rows on wide Desktop screens.
 * Click any stat column header (OVR, POT, PPG, RPG, APG, FG%, MIN) to sort.
 */
@Composable
fun DesktopRosterTable(vm: GameViewModel, lg: League, t: Team, mine: Boolean) {
    // 0 = Role (default), 1 = OVR, 2 = POT, 3 = PPG, 4 = RPG, 5 = APG, 6 = FG%, 7 = MIN
    var sortCol by remember(t.id) { mutableIntStateOf(0) }
    var descending by remember(t.id) { mutableStateOf(true) }

    val roster = lg.rosterOf(t)
    val starterIds = t.plan.slots.map { it.starter }.toSet()
    val reserveIds = t.plan.slots.map { it.reserve }.toSet()

    fun roleOrder(p: Player): Int = when {
        Redshirts.sitting(p) -> 3
        p.id in starterIds -> 0
        p.id in reserveIds -> 1
        else -> 2
    }

    fun fgPct(p: Player): Double = if (p.stats.fga > 0) p.stats.fgm * 100.0 / p.stats.fga else 0.0
    fun mpg(p: Player): Double = if (p.stats.gp > 0) p.stats.sec / 60.0 / p.stats.gp else Tactics.plannedMinutes(t, p.id).toDouble()

    val sorted = remember(roster, sortCol, descending, starterIds, reserveIds) {
        val base = when (sortCol) {
            1 -> roster.sortedByDescending { it.ovr }
            2 -> roster.sortedByDescending { it.pot }
            3 -> roster.sortedByDescending { it.stats.ppg }
            4 -> roster.sortedByDescending { it.stats.rpg }
            5 -> roster.sortedByDescending { it.stats.apg }
            6 -> roster.sortedByDescending { fgPct(it) }
            7 -> roster.sortedByDescending { mpg(it) }
            else -> roster.sortedWith(compareBy<Player> { roleOrder(it) }.thenByDescending { it.ovr })
        }
        if (sortCol == 0 || descending) base else base.reversed()
    }

    fun toggleSort(col: Int) {
        if (sortCol == col) {
            if (col != 0) descending = !descending
        } else {
            sortCol = col
            descending = true
        }
    }

    Section("Roster · ${roster.size} players", action = if (sortCol != 0) "Reset sort" else null, onAction = { sortCol = 0; descending = true })
    Panel(padding = PaddingValues(0.dp)) {
        // Table header row
        Row(
            Modifier.fillMaxWidth().background(P.surface2).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TableHeaderCell("ROLE", 48.dp, align = TextAlign.Start, active = sortCol == 0) { toggleSort(0) }
            Text("PLAYER", style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.weight(1f))
            Text("POS", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(42.dp))
            Text("YR", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(42.dp))
            Text("HT", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(48.dp))
            TableHeaderCell("OVR", 46.dp, active = sortCol == 1, desc = descending) { toggleSort(1) }
            TableHeaderCell("POT", 46.dp, active = sortCol == 2, desc = descending) { toggleSort(2) }
            TableHeaderCell("PPG", 48.dp, active = sortCol == 3, desc = descending) { toggleSort(3) }
            TableHeaderCell("RPG", 46.dp, active = sortCol == 4, desc = descending) { toggleSort(4) }
            TableHeaderCell("APG", 46.dp, active = sortCol == 5, desc = descending) { toggleSort(5) }
            TableHeaderCell("FG%", 52.dp, active = sortCol == 6, desc = descending) { toggleSort(6) }
            TableHeaderCell("MIN", 48.dp, active = sortCol == 7, desc = descending) { toggleSort(7) }
        }
        Hairline()
        sorted.forEachIndexed { idx, p ->
            val you = p.id == lg.heroId
            val roleTag = when {
                Redshirts.sitting(p) -> "RS" to P.accent
                p.id in starterIds -> "STR" to P.good
                p.id in reserveIds -> "ROT" to P.sub
                else -> "BCH" to P.faint
            }
            val rowBg = when {
                you -> P.accentSoft
                idx % 2 == 1 -> P.surface2.copy(alpha = 0.45f)
                else -> Color.Transparent
            }
            Row(
                Modifier.fillMaxWidth().background(rowBg).hoverClick({ vm.openPlayer(p.id) })
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterStart) {
                    Tag(roleTag.first, roleTag.second, filled = roleTag.first == "STR")
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    PlayerJersey(p, t, 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(p.name, style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (you) Tag("YOU", P.accent, filled = true)
                            if (p.out) Tag("INJ", P.bad, filled = true)
                            if (p.walkOn) Tag("WO", P.sub)
                            if (mine && Morale.mood(p) == Mood.TRANSFER) Tag("RISK", P.bad)
                        }
                        if (p.traits.isNotEmpty()) {
                            Text(
                                p.traits.take(2).joinToString(" · ") { it.label },
                                style = T.small.copy(fontSize = 11.sp),
                                color = P.faint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Text(p.posLabel, style = T.small.copy(fontSize = 12.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(42.dp))
                Text(
                    if (p.year == com.nh.hoopscoach.game.PRO_YEAR) "${p.age}" else p.cls,
                    style = T.small.copy(fontSize = 12.sp),
                    color = P.sub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(42.dp),
                )
                Text(Ratings.heightLabel(p.height), style = T.small.copy(fontSize = 12.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(48.dp))
                Box(Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) {
                    DesktopRatingPill(shown(p.ovr), bold = true)
                }
                Box(Modifier.width(46.dp), contentAlignment = Alignment.CenterEnd) {
                    DesktopRatingPill(shown(p.pot), bold = false)
                }
                val hasStats = p.stats.gp > 0
                Text(if (hasStats) fmt1(p.stats.ppg) else "—", style = T.bodyB.copy(fontSize = 13.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                Text(if (hasStats) fmt1(p.stats.rpg) else "—", style = T.small.copy(fontSize = 12.5.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                Text(if (hasStats) fmt1(p.stats.apg) else "—", style = T.small.copy(fontSize = 12.5.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                Text(if (hasStats && p.stats.fga > 0) "${fgPct(p).toInt()}%" else "—", style = T.small.copy(fontSize = 12.5.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
                Text(
                    if (hasStats) fmt1(mpg(p)) else "${planMin(lg, t, p.id)}",
                    style = T.small.copy(fontSize = 12.5.sp),
                    color = if (hasStats) P.sub else P.faint,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(48.dp),
                )
            }
            if (idx < sorted.lastIndex) Hairline()
        }
    }
}

@Composable
private fun TableHeaderCell(
    label: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign = TextAlign.End,
    active: Boolean = false,
    desc: Boolean = true,
    onClick: () -> Unit,
) {
    val arrow = if (!active) "" else if (desc) "↓" else "↑"
    Text(
        "$label$arrow",
        style = T.label.copy(fontSize = 10.sp),
        color = if (active) P.accent else P.sub,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier.width(width).clip(RoundedCornerShape(4.dp)).hoverClick(onClick).padding(vertical = 2.dp),
    )
}

/** Side-by-side AP Top 25 + NET Top 50 PC tables on the League Polls tab. */
@Composable
fun DesktopPollsSplit(vm: GameViewModel, lg: League) {
    val ap = lg.teams.filter { it.ap > 0 }.sortedBy { it.ap }
    val net = lg.teams.sortedBy { it.net }.take(50)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Section(if (lg.user.gp == 0) "Preseason AP Top 25" else "AP Top 25")
            DesktopRankTable(vm, lg, ap, rankOf = { "${it.ap}" }, extraLabel = "NET", extraOf = { "#${it.net}" })
        }
        Column(Modifier.weight(1f)) {
            Section("NET Rankings · Top 50")
            DesktopRankTable(
                vm, lg, net,
                rankOf = { "${it.net}" },
                extraLabel = "AP",
                extraOf = { if (it.ap in 1..25) "#${it.ap}" else "—" },
            )
        }
    }
}

@Composable
private fun DesktopRankTable(
    vm: GameViewModel,
    lg: League,
    teams: List<Team>,
    rankOf: (Team) -> String,
    extraLabel: String,
    extraOf: (Team) -> String,
) {
    Panel(padding = PaddingValues(0.dp)) {
        Row(
            Modifier.fillMaxWidth().background(P.surface2).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("#", style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.width(30.dp))
            Text("TEAM", style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.weight(1f))
            Text("CONF", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(54.dp))
            Text(extraLabel, style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
            Text("REC", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
        }
        Hairline()
        teams.forEachIndexed { idx, t ->
            val mine = t.id == lg.userTeamId
            val bg = when {
                mine -> P.accentSoft
                idx % 2 == 1 -> P.surface2.copy(alpha = 0.45f)
                else -> Color.Transparent
            }
            Row(
                Modifier.fillMaxWidth().background(bg).hoverClick({ vm.push(Route.TeamPage(t.id)) })
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(rankOf(t), style = T.numSm.copy(fontSize = 15.sp), color = if (mine) P.accent else P.sub, modifier = Modifier.width(30.dp))
                TeamBadge(t, 24.dp)
                Spacer(Modifier.width(8.dp))
                Text(t.school, style = T.bodyB.copy(fontSize = 13.5.sp), color = if (mine) P.accent else P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(lg.conf(t.confId).abbr, style = T.small.copy(fontSize = 11.5.sp), color = P.sub, textAlign = TextAlign.Center, modifier = Modifier.width(54.dp))
                Text(extraOf(t), style = T.small.copy(fontSize = 12.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
                Text(t.record, style = T.bodyB.copy(fontSize = 13.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(52.dp))
            }
            if (idx < teams.lastIndex) Hairline()
        }
    }
}

/** Aligned PC Conference Standings Data Table. */
@Composable
fun DesktopStandingsTable(vm: GameViewModel, lg: League, confId: Int) {
    val rows = Season.standings(lg, confId)
    Panel(padding = PaddingValues(0.dp)) {
        Row(
            Modifier.fillMaxWidth().background(P.surface2).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("#", style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.width(32.dp))
            Text("TEAM", style = T.label.copy(fontSize = 10.sp), color = P.sub, modifier = Modifier.weight(1f))
            Text("CONF", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
            Text("OVR", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
            Text("WIN%", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
            Text("AP", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            Text("NET", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
            Text("RTG", style = T.label.copy(fontSize = 10.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
        }
        Hairline()
        rows.forEachIndexed { idx, t ->
            val mine = t.id == lg.userTeamId
            val bg = when {
                mine -> P.accentSoft
                idx % 2 == 1 -> P.surface2.copy(alpha = 0.45f)
                else -> Color.Transparent
            }
            val pctStr = if (t.gp > 0) ".${((t.winPct * 1000).toInt()).toString().padStart(3, '0')}" else "—"
            val rtg = Tactics.teamRating(lg, t)
            Row(
                Modifier.fillMaxWidth().background(bg).hoverClick({ vm.push(Route.TeamPage(t.id)) })
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${idx + 1}", style = T.numSm.copy(fontSize = 15.sp), color = if (mine) P.accent else P.sub, modifier = Modifier.width(32.dp))
                TeamBadge(t, 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(t.school, style = T.bodyB.copy(fontSize = 14.sp), color = if (mine) P.accent else P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(t.confRecord, style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                Text(t.record, style = T.small.copy(fontSize = 13.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                Text(pctStr, style = T.small.copy(fontSize = 13.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(58.dp))
                Text(if (t.ap in 1..25) "#${t.ap}" else "—", style = T.small.copy(fontSize = 13.sp), color = if (t.ap in 1..25) P.accent else P.faint, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                Text(if (t.gp > 0) "#${t.net}" else "—", style = T.small.copy(fontSize = 13.sp), color = P.sub, textAlign = TextAlign.End, modifier = Modifier.width(50.dp))
                Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterEnd) {
                    DesktopRatingPill(rtg, bold = true)
                }
            }
            if (idx < rows.lastIndex) Hairline()
        }
    }
}

@Composable
private fun DesktopRatingPill(value: Int, bold: Boolean = true) {
    val c = tier(value)
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier.clip(shape)
            .background(c.copy(alpha = if (bold) 0.18f else 0.1f))
            .border(1.dp, c.copy(alpha = if (bold) 0.45f else 0.25f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$value",
            style = if (bold) T.numSm.copy(fontSize = 14.5.sp) else T.bodyB.copy(fontSize = 12.5.sp),
            color = c,
            maxLines = 1,
        )
    }
}

private fun fmt1(v: Double): String {
    val tenths = kotlin.math.round(v * 10.0).toInt()
    return "${tenths / 10}.${kotlin.math.abs(tenths % 10)}"
}

/** Compact quick-jump card on Today pointing to the dedicated desktop sidebar hubs. */
@Composable
fun DesktopTodayHubLinks(vm: GameViewModel, lg: League) {
    Section("Sidebar hubs")
    GroupList(
        listOf(
            Triple(
                if (lg.playerMode) "Player Hub" else "Coach Desk",
                if (lg.playerMode) "Inbox, medical, shootaround, badges & legacy" else "Tasks, season goals, binder, events & compliance",
                BigScreen.DesktopSubView.OFFICE,
            ),
            Triple(
                "Media & Buzz",
                "Dispatch, storylines, TV schedule, pick'em, Top 10 & headlines",
                BigScreen.DesktopSubView.MEDIA,
            ),
            Triple(
                "Watchlist",
                "Conference snapshot, followed programs & rivalries",
                BigScreen.DesktopSubView.WATCHLIST,
            ),
        ),
    ) { (title, sub, dest) ->
        ListRow(onClick = { vm.stack.clear(); BigScreen.desktopView = dest }) {
            Column(Modifier.weight(1f)) {
                Text(title, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink)
                Text(sub, style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Chevron()
        }
    }
}

/** Dedicated PC sidebar tab: Coach Desk (or Player Hub in Player Mode). */
@Composable
fun DesktopOfficeScreen(vm: GameViewModel, lg: League) {
    val u = lg.user
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            item {
                ScreenHeader(
                    "Season ${lg.season} · ${u.school}",
                    if (lg.playerMode) "Player Hub" else "Coach Desk",
                    if (lg.playerMode) "Inbox, medical status, shootaround, badges, rival & legacy"
                    else "Front-office tasks, goals, binder, campus events & compliance",
                ) {
                    TeamBadge(u, 44.dp)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    if (lg.playerMode) {
                        Column(Modifier.weight(1.15f)) {
                            PlayerInbox(vm, lg)
                            RivalTodayCard(vm, lg)
                            if (lg.lineage.isNotEmpty()) LegacyCard(vm, lg)
                        }
                        Column(Modifier.weight(1f)) {
                            HeroMedicalCard(vm, lg)
                            ShootaroundCard(vm, lg)
                            HeroBadgesCard(vm, lg)
                            BinderTodayCard(vm, lg)
                        }
                    } else {
                        Column(Modifier.weight(1.15f)) {
                            CoachDeskCards(vm, lg)
                            GoalsCard(lg)
                            NcaaCaseCard(vm, lg)
                            TitleDefenseCard(lg)
                        }
                        Column(Modifier.weight(1f)) {
                            BinderTodayCard(vm, lg)
                            MidnightMadnessCard(vm, lg)
                            SummerTourCard(vm, lg)
                            InjuryReport(vm, lg, u)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        com.nh.hoopscoach.PlatformLazyVerticalScrollbar(
            listState,
            Modifier.align(Alignment.CenterEnd).padding(end = 2.dp, top = 6.dp, bottom = 6.dp),
        )
    }
}

/** Dedicated PC sidebar tab: Media & Buzz (Dispatch, Storylines, TV, Pick'em, Top 10, Headlines). */
@Composable
fun DesktopMediaScreen(vm: GameViewModel, lg: League) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            item {
                ScreenHeader(
                    "Season ${lg.season} · National Coverage",
                    "Media & Buzz",
                    "Dispatch, storylines, season preview, broadcasts, highlights & headlines",
                ) {
                    SmallButton("All news", primary = true) { vm.push(Route.News) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1.15f)) {
                        DispatchCard(vm, lg)
                        StorylinesPanel(vm, lg)
                        PreviewCard(vm, lg)
                        LatestMyMoment(vm, lg)
                        if (lg.playerMode) SocialStrip(vm, lg)
                    }
                    Column(Modifier.weight(1f)) {
                        TvCard(vm, lg)
                        MarqueeCard(vm, lg)
                        PickemCard(vm, lg)
                        TopTenCard(vm, lg)
                        Headlines(vm, lg)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        com.nh.hoopscoach.PlatformLazyVerticalScrollbar(
            listState,
            Modifier.align(Alignment.CenterEnd).padding(end = 2.dp, top = 6.dp, bottom = 6.dp),
        )
    }
}

/** Dedicated PC sidebar tab: Watchlist & Conference Snapshot. */
@Composable
fun DesktopWatchlistScreen(vm: GameViewModel, lg: League) {
    val u = lg.user
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            item {
                ScreenHeader(
                    "Season ${lg.season} · ${lg.conf(u.confId).name}",
                    "Watchlist",
                    "Conference race, followed schools & coaches, and rivalry tracker",
                ) {
                    SmallButton("Rivalries") { vm.push(Route.Rivalries) }
                    Spacer(Modifier.width(6.dp))
                    SmallButton("Explore", primary = true) { vm.push(Route.Explore) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        ConfSnapshot(vm, lg, u)
                    }
                    Column(Modifier.weight(1f)) {
                        FollowingCard(vm, lg)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        com.nh.hoopscoach.PlatformLazyVerticalScrollbar(
            listState,
            Modifier.align(Alignment.CenterEnd).padding(end = 2.dp, top = 6.dp, bottom = 6.dp),
        )
    }
}
