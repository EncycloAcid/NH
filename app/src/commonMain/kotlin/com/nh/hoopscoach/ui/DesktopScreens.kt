package com.nh.hoopscoach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nh.hoopscoach.PlatformVerticalScrollbar
import com.nh.hoopscoach.game.Badge
import com.nh.hoopscoach.game.Badges
import com.nh.hoopscoach.game.Clubhouse
import com.nh.hoopscoach.game.CoachDesk
import com.nh.hoopscoach.game.Family
import com.nh.hoopscoach.game.Game
import com.nh.hoopscoach.game.GameType
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.Marquee
import com.nh.hoopscoach.game.Mood
import com.nh.hoopscoach.game.Morale
import com.nh.hoopscoach.game.NbaCoach
import com.nh.hoopscoach.game.OffCourt
import com.nh.hoopscoach.game.Phase
import com.nh.hoopscoach.game.Player
import com.nh.hoopscoach.game.PlayerCareer
import com.nh.hoopscoach.game.ProLeague
import com.nh.hoopscoach.game.ProSeason
import com.nh.hoopscoach.game.Rankings
import com.nh.hoopscoach.game.Ratings
import com.nh.hoopscoach.game.Redshirts
import com.nh.hoopscoach.game.Rival
import com.nh.hoopscoach.game.Road
import com.nh.hoopscoach.game.Schedule
import com.nh.hoopscoach.game.Season
import com.nh.hoopscoach.game.SeasonCalendar
import com.nh.hoopscoach.game.Shoes
import com.nh.hoopscoach.game.Storylines
import com.nh.hoopscoach.game.Tactics
import com.nh.hoopscoach.game.Team
import com.nh.hoopscoach.game.Trades
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- Shared desktop icons & helpers ----------

private object DashIcons {
    private fun line(name: String, d: String, weight: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = weight,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()

    val Flame = line("flame", "M12 2.5c2 3.2 5.5 5.4 5.5 9.8a5.5 5.5 0 1 1-11 0c0-2.1 1-4.1 2.2-5.4-.1 1.7.7 2.8 1.6 3.2C10.1 7.6 10.6 4.7 12 2.5z")
    val Check = line("check", "M5 12.5l4.5 4.5L19 7.5", weight = 2.2f)
    val Cross = line("cross", "M6 6l12 12 M18 6L6 18", weight = 2.2f)
    val Tag = line("tag", "M4 12V5a1 1 0 0 1 1-1h7l8 8-7 7-9-9z M8.5 8.5h.01")
    val Question = line("question", "M9.5 9a2.8 2.8 0 0 1 5.3.9c0 1.8-2.8 2.2-2.8 4.1 M12 18.2h.01", weight = 2.1f)
}

/** A pending decision shown in the Dashboard Decisions list and signaled by the sidebar orange dot. */
data class DesktopDecision(
    val category: String,
    val title: String,
)

/** Collects active pending decisions for either Player Mode or Coach Mode. */
fun desktopPendingDecisions(lg: League): List<DesktopDecision> {
    val out = mutableListOf<DesktopDecision>()
    val isPlayer = lg.playerMode && !NbaCoach.active(lg)
    if (isPlayer) {
        val r = lg.road
        r?.press?.let { pr ->
            out += DesktopDecision("Press Conference", pr.topic.ifBlank { "The Media Wants Answers" })
        }
        OffCourt.life(lg)?.let { life ->
            out += DesktopDecision("Off-Court", life.title)
        }
        if (PlayerCareer.goalDue(lg)) {
            out += DesktopDecision("Season Goal", "Set Your Target for ${lg.season}")
        }
        if (Shoes.designPending(lg) != null) {
            out += DesktopDecision("Signature Shoe", "Design This Season's Model")
        }
        Family.call(lg)?.let { call ->
            out += DesktopDecision("Family", call.title)
        }
        Storylines.pending(lg).forEach { s ->
            out += DesktopDecision("Team Chemistry", Storylines.title(s))
        }
        if (r != null && r.suitors.isNotEmpty()) {
            out += DesktopDecision("Trade Request", "${r.suitors.size} Teams Made Offers")
        }
        lg.tv?.takeIf { it.season == lg.season && lg.day - it.day <= 6 && it.answered < 0 }?.let { seg ->
            out += DesktopDecision("Media", seg.topic)
        }
    } else {
        Clubhouse.bigGame(lg)?.let {
            out += DesktopDecision("Pregame Speech", "Address the Locker Room")
        }
        if (CoachDesk.active(lg) && CoachDesk.predictionDue(lg)) {
            out += DesktopDecision("Preseason Call", "Make an On-the-Record Prediction")
        }
        CoachDesk.current(lg).forEach { pr ->
            val cat = when (pr.kind) {
                "press" -> "Press Conference"
                "media" -> "Media Day"
                "senior" -> "Senior Night"
                else -> "Mailbag"
            }
            out += DesktopDecision(cat, pr.label.ifBlank { pr.question.take(40) })
        }
        Clubhouse.incident(lg)?.let { inc ->
            out += DesktopDecision("Team Chemistry", inc.title)
        }
        Storylines.pending(lg).forEach { s ->
            out += DesktopDecision("Storyline", Storylines.title(s))
        }
        OffCourt.booster(lg)?.let { rq ->
            out += DesktopDecision("Booster Call", rq.title)
        }
        lg.tv?.takeIf { it.season == lg.season && lg.day - it.day <= 6 && it.answered < 0 }?.let { seg ->
            out += DesktopDecision("Media", seg.topic)
        }
    }
    return out
}

/** Circular OVR badge ring used in the desktop sidebar header. */
@Composable
fun DesktopOvrRing(
    value: Int,
    size: Dp = 40.dp,
    ringColor: Color = P.gold,
    onClick: (() -> Unit)? = null,
) {
    val track = P.line
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(P.bg)
            .then(if (onClick != null) Modifier.hoverClick(onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) {
            val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            val sweep = (value.coerceIn(10, 99) / 99f * 360f).coerceIn(40f, 360f)
            drawArc(ringColor, -90f, sweep, false, style = stroke)
        }
        Text(
            "$value",
            style = T.bodyB.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = P.ink,
            maxLines = 1,
        )
    }
}

private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

private fun desktopGameDate(lg: League, day: Int): String = runCatching {
    if (lg.pro) {
        LocalDate.of((lg.season - 1).coerceAtLeast(1950), 10, 22).plusDays((day - 1).coerceAtLeast(0).toLong()).format(DATE_FMT)
    } else {
        SeasonCalendar.dateOf(lg.season, day.coerceIn(1, Schedule.LAST_DAY)).format(DATE_FMT)
    }
}.getOrDefault("Day $day")

private fun formatComma(n: Int): String = String.format(Locale.US, "%,d", n)

private fun streakLabel(streak: Int): String = when {
    streak > 0 -> "W$streak"
    streak < 0 -> "L${-streak}"
    else -> "—"
}

private fun leagueStatRank(lg: League, p: Player, selector: (Player) -> Double): Int {
    if (p.stats.gp <= 0) return 0
    val mine = selector(p)
    var better = 0
    for (other in lg.players) {
        if (other.id != p.id && other.teamId >= 0 && other.stats.gp > 0 && selector(other) > mine) {
            better++
        }
    }
    return better + 1
}

private fun ordinalShort(n: Int): String {
    if (n <= 0) return ""
    val m100 = n % 100
    val suf = if (m100 in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suf"
}

private enum class FeedKind { RIVALRY, BADGE, BUSINESS, WIN, LOSS, STORY }

private data class DesktopFeedItem(
    val kind: FeedKind,
    val tag: String,
    val body: String,
    val onClick: () -> Unit,
)

/**
 * Primary 3-column PC Dashboard modeled cleanly after the minimal obsidian & warm-orange reference UI:
 * - Header: Player/Team title + Season pill + primary Simulate / Play action button.
 * - Left column: Compact Next Up matchup card + borderless Conference standings list.
 * - Center column: Centered big record + 4 KPIs + Season Averages & Career Totals + Decisions list.
 * - Right column: 2-column Career / Season Feed grid with color-coded header strips.
 */
@Composable
fun DesktopDashboardScreen(vm: GameViewModel, lg: League) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val u = lg.user
    val isNbaCoach = NbaCoach.active(lg)
    val isPlayer = lg.playerMode && !isNbaCoach && lg.hero != null
    val hero = if (isPlayer) lg.hero else null
    val gameToday = Season.userGameToday(lg)
    val nextGame = gameToday ?: Season.nextUserGame(lg)
    val standings = if (lg.pro) ProSeason.standings(lg, u.confId) else Season.standings(lg, u.confId)
    val confPos = (standings.indexOfFirst { it.id == u.id } + 1).coerceAtLeast(1)
    val teamOvr = Tactics.teamRating(lg, u)
    val teamOff = Tactics.teamRating(lg, u) { Ratings.offense(it) }
    val teamDef = Tactics.teamRating(lg, u) { Ratings.defense(it) }
    val decisions = desktopPendingDecisions(lg)
    val scroll = rememberScrollState()

    // Wire PC keyboard shortcuts (Space / Enter / S) directly on the Dashboard.
    val offseason = lg.phase == Phase.WRAP_UP || lg.phase == Phase.OFFSEASON
    SideEffect {
        val hasMoreReg = lg.phase == Phase.REGULAR && lg.games.any {
            !it.played && it.involves(lg.userTeamId) && (lg.pro || it.day <= Schedule.REG_DAYS)
        }
        vm.keyPrimary = when {
            offseason -> { -> vm.select(Tab.TODAY) }
            gameToday != null -> { -> vm.startLive() }
            hasMoreReg -> { -> vm.simToNextGame() }
            else -> { -> vm.simDay() }
        }
        vm.keySim = if (offseason) null else { -> vm.simDay() }
    }
    DisposableEffect(Unit) { onDispose { vm.keyPrimary = null; vm.keySim = null } }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            // ---------- Header Row ----------
            DashboardHeaderRow(vm, lg, hero, u, isPlayer, isNbaCoach, gameToday)

            Spacer(Modifier.height(18.dp))

            // ---------- 3-Column Body ----------
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // ===== Column 1 (Left ~26%): Next Up + Conference Standings =====
                Column(Modifier.weight(0.27f)) {
                    Text("Next up", style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink)
                    Spacer(Modifier.height(8.dp))
                    NextUpCompactCard(vm, lg, u, nextGame)
                    Spacer(Modifier.height(8.dp))
                    OrangeLink("Schedule") { vm.push(Route.Schedule(u.id)) }

                    Spacer(Modifier.height(20.dp))
                    ConferenceStandingsList(vm, lg, u, standings)
                    Spacer(Modifier.height(8.dp))
                    OrangeLink("League Standings") {
                        vm.stack.clear()
                        BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                        vm.leagueConf = u.confId
                        vm.leagueTab = if (lg.pro) 0 else 1
                        vm.select(Tab.LEAGUE)
                    }
                }

                // ===== Column 2 (Center ~35%): Record Hero + Stats + Decisions =====
                Column(Modifier.weight(0.35f)) {
                    // Giant Record Hero
                    Column(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "${u.w}-${u.l}",
                            style = T.bodyB.copy(
                                fontSize = 52.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-1.2).sp,
                            ),
                            color = P.ink,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(2.dp))
                        val subtitle = when {
                            lg.phase == Phase.PLAYOFFS -> userSeries(lg)?.let { s ->
                                val mine = if (s.hi == u.id) s.hiWins else s.loWins
                                val oppW = if (s.hi == u.id) s.loWins else s.hiWins
                                val opp = lg.team(if (s.hi == u.id) s.lo else s.hi)
                                "Playoffs · $mine-$oppW vs ${opp.abbr}"
                            } ?: "${ordinalShort(confPos)} in conference"
                            else -> "${ordinalShort(confPos)} in conference"
                        }
                        Text(subtitle, style = T.body.copy(fontSize = 13.5.sp), color = P.sub, maxLines = 1)

                        Spacer(Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val sText = streakLabel(u.streak)
                            val sColor = when {
                                u.streak > 0 -> P.good
                                u.streak < 0 -> P.bad
                                else -> P.sub
                            }
                            if (hero != null) {
                                MiniKpi("${shown(hero.ovr)}", "OVR", P.ink)
                                MiniKpi("${PlayerCareer.score(lg, hero)}", "GOAT", P.gold)
                                MiniKpi("${hero.skillPts}", "SP", P.gold)
                                MiniKpi(sText, "STREAK", sColor)
                            } else {
                                MiniKpi("$teamOvr", "OVR", P.ink)
                                if (!lg.pro && u.ap in 1..25) {
                                    MiniKpi("#${u.ap}", "AP RANK", P.gold)
                                } else {
                                    MiniKpi("$teamOff", "OFF", P.gold)
                                }
                                if (!lg.pro) {
                                    MiniKpi(u.confRecord, "CONF", P.gold)
                                } else {
                                    MiniKpi("$teamDef", "DEF", P.gold)
                                }
                                MiniKpi(sText, "STREAK", sColor)
                            }
                        }
                    }

                    Spacer(Modifier.height(26.dp))

                    // Two-column stat block
                    if (hero != null) {
                        PlayerStatsColumns(vm, lg, hero)
                    } else {
                        CoachStatsColumns(vm, lg, u, teamOff, teamDef)
                    }

                    Spacer(Modifier.height(24.dp))

                    // Decisions list
                    Text("Decisions", style = T.head.copy(fontSize = 14.5.sp), color = P.ink)
                    Spacer(Modifier.height(8.dp))
                    val destHub = if (isPlayer) BigScreen.DesktopSubView.OFF_COURT else BigScreen.DesktopSubView.OFFICE
                    if (decisions.isEmpty()) {
                        Hairline()
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("All caught up", style = T.small.copy(fontSize = 12.5.sp), color = P.faint, modifier = Modifier.width(116.dp))
                            Text("No pending decisions right now", style = T.small.copy(fontSize = 12.5.sp), color = P.sub)
                        }
                        Hairline()
                    } else {
                        decisions.take(4).forEachIndexed { idx, d ->
                            if (idx > 0) Hairline()
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .hoverClick({
                                        vm.stack.clear()
                                        BigScreen.desktopView = destHub
                                    })
                                    .padding(vertical = 10.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    d.category,
                                    style = T.small.copy(fontSize = 12.5.sp),
                                    color = P.sub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(120.dp),
                                )
                                Text(
                                    d.title,
                                    style = T.bodyB.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                    color = P.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Hairline()
                    }
                    Spacer(Modifier.height(8.dp))
                    OrangeLink(if (isPlayer) "Off-Court" else "Coach Desk") {
                        vm.stack.clear()
                        BigScreen.desktopView = destHub
                    }
                }

                // ===== Column 3 (Right ~38%): Career / Season Feed (2x3 Grid) =====
                Column(Modifier.weight(0.38f)) {
                    Text(
                        if (isPlayer) "Career Feed" else "Season Feed",
                        style = T.head.copy(fontSize = 15.5.sp),
                        color = P.ink,
                    )
                    Spacer(Modifier.height(10.dp))
                    val feed = buildFeedItems(vm, lg, u, hero)
                    if (feed.isEmpty()) {
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .background(P.surface).border(1.dp, P.line, RoundedCornerShape(8.dp))
                                .padding(14.dp),
                        ) {
                            Text(
                                "Simulate games to build your feed of wins, milestones, badges, and headlines.",
                                style = T.small.copy(fontSize = 12.5.sp),
                                color = P.sub,
                            )
                        }
                    } else {
                        feed.chunked(2).forEachIndexed { rowIdx, pair ->
                            if (rowIdx > 0) Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FeedCard(pair[0], Modifier.weight(1f))
                                if (pair.size > 1) {
                                    FeedCard(pair[1], Modifier.weight(1f))
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OrangeLink("Full Timeline") {
                        if (lg.pro) {
                            vm.stack.clear()
                            BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                            vm.select(Tab.CAREER)
                        } else {
                            vm.push(Route.History(HistoryKind.TIMELINE))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
        PlatformVerticalScrollbar(
            scroll,
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 6.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun DashboardHeaderRow(
    vm: GameViewModel,
    lg: League,
    hero: Player?,
    u: Team,
    isPlayer: Boolean,
    isNbaCoach: Boolean,
    gameToday: Game?,
) {
    var menu by remember { mutableStateOf(false) }
    val title = when {
        hero != null -> "${hero.name} — ${u.name}"
        lg.pro -> "${u.name} — Coach ${lg.userCoach.name}"
        else -> "${u.school} ${u.mascot}"
    }
    val seasonBadge = when {
        lg.pro && hero != null -> "PRO SEASON ${hero.proYears + 1}"
        lg.pro -> "NBA SEASON ${lg.season}"
        hero != null -> "SEASON ${lg.season} · ${hero.cls}"
        else -> "SEASON ${lg.season} · ${lg.conf(u.confId).abbr}"
    }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = T.head.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
                color = P.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(12.dp))
            val pillShape = RoundedCornerShape(6.dp)
            Box(
                Modifier.clip(pillShape)
                    .background(if (P.dark) Color(0xFF2B1D14) else P.accentSoft)
                    .border(1.dp, P.accent.copy(alpha = 0.42f), pillShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    seasonBadge.uppercase(),
                    style = T.label.copy(fontSize = 10.sp, letterSpacing = 0.7.sp),
                    color = P.accent,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        // Right action cluster: Play live (if game today) + primary "▶ Simulate next game" + ⋮ menu
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (gameToday != null) {
                DashboardActionButton(
                    label = "Play live",
                    showPlayIcon = false,
                    accent = false,
                    onClick = { vm.startLive() },
                )
            }
            val simLabel = when {
                gameToday != null -> "Simulate next game"
                lg.phase == Phase.REGULAR && lg.games.any { !it.played && it.involves(u.id) && (lg.pro || it.day <= Schedule.REG_DAYS) } -> "Simulate next game"
                lg.phase == Phase.REGULAR -> "Advance day"
                else -> "Simulate round"
            }
            DashboardActionButton(
                label = simLabel,
                showPlayIcon = true,
                accent = false,
                onClick = {
                    when {
                        gameToday != null -> vm.simDay()
                        lg.phase == Phase.REGULAR && lg.games.any { !it.played && it.involves(u.id) && (lg.pro || it.day <= Schedule.REG_DAYS) } -> vm.simToNextGame()
                        else -> vm.simDay()
                    }
                },
            )
            Box {
                val btnShape = RoundedCornerShape(7.dp)
                Box(
                    Modifier.size(34.dp).clip(btnShape)
                        .background(if (menu) P.accentSoft else P.surface2)
                        .border(1.dp, P.line, btnShape)
                        .hoverClick({ menu = true }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.MoreVert, "More sim options", tint = if (menu) P.accent else P.sub, modifier = Modifier.size(16.dp))
                }
                DesktopSimMenu(vm, lg, menu) { menu = false }
            }
        }
    }
}

@Composable
internal fun DashboardActionButton(
    label: String,
    showPlayIcon: Boolean = true,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(7.dp)
    val bg = if (accent) P.accent else P.surface2
    val border = if (accent) P.accent else Color(0xFF383C46).takeIf { P.dark } ?: P.line
    val fg = if (accent) P.onAccent else P.ink
    Row(
        Modifier.height(34.dp).clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .hoverClick(onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showPlayIcon) {
            Icon(Icons.Default.PlayArrow, null, tint = fg, modifier = Modifier.size(15.dp))
        }
        Text(
            label,
            style = T.bodyB.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = fg,
            maxLines = 1,
        )
    }
}

/** Shared sim-ahead menu supporting both College and Pro seasons. */
@Composable
internal fun DesktopSimMenu(vm: GameViewModel, lg: League, expanded: Boolean, onDismiss: () -> Unit) {
    val u = lg.user
    AppMenu(expanded, onDismiss, title = "Sim ahead") {
        fun pick(a: () -> Unit) { onDismiss(); a() }
        if (lg.pro) {
            fun gamesBefore(day: Int) = lg.games.count { it.involves(u.id) && !it.played && it.day < day && it.type != GameType.CUP }
            fun games(n: Int) = "$n ${if (n == 1) "game" else "games"}"
            if (lg.phase == Phase.REGULAR) {
                AppMenuItem("Sim one week", "The next 7 days (W)", MenuIcons.Week) { pick { vm.simDays(7) } }
                val deadline = Trades.deadlineDay(lg)
                if (lg.day < deadline - 1) {
                    AppMenuItem("Sim to trade deadline", "${games(gamesBefore(deadline - 1))} away", MenuIcons.Swap) {
                        pick { vm.simUntil("Simulating to the trade deadline", deadline - 1 - lg.day) { it.day >= deadline - 1 || it.phase != Phase.REGULAR } }
                    }
                }
                if (lg.day < ProLeague.allStarDay(lg)) {
                    AppMenuItem("Sim to All-Star break", "${games(gamesBefore(ProLeague.allStarDay(lg)))} away", MenuIcons.Star) {
                        pick { vm.simUntil("Simulating to the All-Star break", ProLeague.allStarDay(lg) - lg.day) { it.day >= ProLeague.allStarDay(it) } }
                    }
                }
                AppMenuItem("Sim to playoffs", "${games(gamesBefore(ProLeague.lastDay(lg) + 1))} left", MenuIcons.Bracket) {
                    pick { vm.simToPhase(Phase.PLAYOFFS, "Simulating the regular season", ProLeague.lastDay(lg) - lg.day + 1) }
                }
                AppMenuDivider()
            }
            AppMenuItem("Sim to end of season", "Through the Finals", MenuIcons.Trophy) {
                pick { vm.simUntil("Simulating the rest of the season") { it.phase == Phase.OFFSEASON } }
            }
        } else {
            val left = lg.games.count { it.involves(u.id) && !it.played && it.day <= Schedule.REG_DAYS }
            if (lg.phase == Phase.REGULAR) {
                AppMenuItem("Sim one week", "The next 7 days (W)", MenuIcons.Week) { pick { vm.simDays(7) } }
                AppMenuItem("Sim to conference tournament", "$left regular-season ${if (left == 1) "game" else "games"} left", MenuIcons.Calendar) {
                    pick { vm.simToPhase(Phase.CONF_TOURNEY, "Simulating the regular season", Schedule.REG_DAYS - lg.day + 1) }
                }
            }
            if (lg.phase != Phase.NCAA) {
                AppMenuItem("Sim to Selection Sunday", "Conference tournaments, then the bracket", MenuIcons.Bracket) {
                    pick { vm.simToPhase(Phase.NCAA, "Simulating to Selection Sunday") }
                }
            }
            AppMenuDivider()
            AppMenuItem("Sim to end of season", "Through the national championship", MenuIcons.Trophy) {
                pick { vm.simToPhase(Phase.WRAP_UP, "Simulating the rest of the season") }
            }
        }
        AppMenuDivider()
        AppMenuItem("Help & glossary", "How to play, and what every term means", MenuIcons.Help) { pick { vm.push(Route.Help("")) } }
    }
}

@Composable
private fun NextUpCompactCard(vm: GameViewModel, lg: League, u: Team, g: Game?) {
    val shape = RoundedCornerShape(9.dp)
    if (g == null) {
        Column(
            Modifier.fillMaxWidth().clip(shape)
                .background(P.surface)
                .border(1.dp, P.line, shape)
                .padding(12.dp),
        ) {
            Text(if (lg.pro) proPhase(lg) else Season.statusLine(lg), style = T.bodyB.copy(fontSize = 13.sp), color = P.ink)
            Spacer(Modifier.height(3.dp))
            Text("No scheduled opponent yet.", style = T.small.copy(fontSize = 11.5.sp), color = P.sub)
        }
        return
    }
    val opp = lg.team(g.opp(u.id))
    val oppOvr = Tactics.teamRating(lg, opp)
    val isRival = lg.rivalry(g) != null || (Rival.active(lg)?.let { Rival.isDuel(lg, g) } == true)
    val marquee = Marquee.label(lg, g)
    val badge = when {
        isRival -> "RIVALRY"
        g.type == GameType.PLAYOFF -> "PLAYOFFS"
        g.type == GameType.CUP -> "CUP NIGHT"
        g.type == GameType.NCAA -> "NCAA"
        g.type == GameType.CONF_TOURNEY -> "TOURNEY"
        marquee.isNotEmpty() -> marquee.take(14).uppercase()
        else -> if (g.neutral) "NEUTRAL" else if (g.home == u.id) "HOME" else "AWAY"
    }
    val warmBorder = if (P.dark) {
        if (isRival) Color(0xFF573623) else Color(0xFF3A2D26)
    } else P.line
    val topBg = if (P.dark) Color(0xFF1D1917) else P.surface
    val bottomBg = if (P.dark) Color(0xFF211C18) else P.surface2

    Column(
        Modifier.fillMaxWidth().clip(shape)
            .border(1.dp, warmBorder, shape),
    ) {
        // Opponent row
        Row(
            Modifier.fillMaxWidth()
                .background(topBg)
                .hoverClick({ vm.push(Route.TeamPage(opp.id)) })
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (lg.pro) opp.name else opp.school,
                    style = T.bodyB.copy(fontSize = 13.5.sp),
                    color = P.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${opp.record} · OVR $oppOvr",
                    style = T.small.copy(fontSize = 11.sp),
                    color = P.sub,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                badge,
                style = T.label.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp),
                color = if (isRival || g.type == GameType.PLAYOFF || g.type == GameType.NCAA) P.accent else P.faint,
                maxLines = 1,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(warmBorder.copy(alpha = 0.8f)))
        // User team row
        Row(
            Modifier.fillMaxWidth()
                .background(bottomBg)
                .hoverClick({ vm.push(Route.TeamPage(u.id)) })
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (lg.pro) u.school else u.school,
                    style = T.bodyB.copy(fontSize = 13.5.sp),
                    color = P.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val loc = when {
                    g.neutral -> "Neutral"
                    g.home == u.id -> "Home"
                    else -> "Away"
                }
                Text(
                    "${u.record} · $loc",
                    style = T.small.copy(fontSize = 11.sp),
                    color = P.sub,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                desktopGameDate(lg, g.day),
                style = T.small.copy(fontSize = 11.5.sp),
                color = P.sub,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConferenceStandingsList(vm: GameViewModel, lg: League, u: Team, standings: List<Team>) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Conference", style = T.bodyB.copy(fontSize = 12.5.sp), color = P.ink, modifier = Modifier.weight(1f))
        Text("OVR", style = T.label.copy(fontSize = 10.sp, letterSpacing = 0.5.sp), color = P.sub)
    }
    Hairline()
    Spacer(Modifier.height(4.dp))

    val userIdx = standings.indexOfFirst { it.id == u.id }
    val shown = if (standings.size <= 11) {
        standings.mapIndexed { idx, t -> idx + 1 to t }
    } else {
        val top = standings.take(10).mapIndexed { idx, t -> idx + 1 to t }
        if (userIdx >= 10) top + listOf((userIdx + 1) to standings[userIdx]) else standings.take(11).mapIndexed { idx, t -> idx + 1 to t }
    }

    shown.forEach { (rank, t) ->
        val mine = t.id == u.id
        val ovr = Tactics.teamRating(lg, t)
        val rowShape = RoundedCornerShape(6.dp)
        Row(
            Modifier.fillMaxWidth()
                .clip(rowShape)
                .background(if (mine) P.accentSoft else Color.Transparent)
                .hoverClick({ vm.push(Route.TeamPage(t.id)) })
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$rank",
                style = T.small.copy(fontSize = 11.5.sp),
                color = if (mine) P.accent else P.faint,
                textAlign = TextAlign.End,
                modifier = Modifier.width(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                if (lg.pro) t.school else t.school,
                style = T.bodyB.copy(fontSize = 12.5.sp, fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal),
                color = if (mine) P.accent else P.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "$ovr",
                style = T.small.copy(fontSize = 12.sp, fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal),
                color = if (mine) P.accent else P.sub,
            )
        }
    }
}

@Composable
private fun MiniKpi(value: String, label: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = T.bodyB.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = valueColor, maxLines = 1)
        Spacer(Modifier.height(1.dp))
        Text(label, style = T.label.copy(fontSize = 9.sp, letterSpacing = 0.6.sp), color = P.faint, maxLines = 1)
    }
}

@Composable
private fun PlayerStatsColumns(vm: GameViewModel, lg: League, hero: Player) {
    val s = hero.stats
    val hasGp = s.gp > 0
    val ptsRank = if (hasGp) leagueStatRank(lg, hero) { it.stats.ppg } else 0
    val rebRank = if (hasGp) leagueStatRank(lg, hero) { it.stats.rpg } else 0
    val astRank = if (hasGp) leagueStatRank(lg, hero) { it.stats.apg } else 0

    val careerGp = hero.career.sumOf { it.s.gp } + s.gp
    val careerPts = hero.career.sumOf { it.s.pts } + s.pts
    val careerReb = hero.career.sumOf { it.s.reb } + s.reb
    val careerAst = hero.career.sumOf { it.s.ast } + s.ast
    val badgesEarned = Badges.of(lg, hero).size
    val badgesTotal = Badge.entries.size
    val level = hero.careerLevels + 1
    val xpNeed = Ratings.xpNeeded()

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Season Averages", style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink)
            Spacer(Modifier.height(8.dp))
            StatKeyVal("Points", if (hasGp) "${fmt1(s.ppg)} (${ordinalShort(ptsRank)})" else "—")
            StatKeyVal("Rebounds", if (hasGp) "${fmt1(s.rpg)} (${ordinalShort(rebRank)})" else "—")
            StatKeyVal("Assists", if (hasGp) "${fmt1(s.apg)} (${ordinalShort(astRank)})" else "—")
            StatKeyVal("Steals", if (hasGp) fmt1(s.spg) else "—")
            StatKeyVal("Blocks", if (hasGp) fmt1(s.bpg) else "—")
            Spacer(Modifier.height(6.dp))
            OrangeLink("Attributes") {
                vm.stack.clear()
                BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                vm.meTab = 0
                vm.select(Tab.RECRUIT)
            }
        }
        Column(Modifier.weight(1f)) {
            Text("Career Totals", style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink)
            Spacer(Modifier.height(8.dp))
            StatKeyVal("Games", formatComma(careerGp))
            StatKeyVal("Points", formatComma(careerPts))
            StatKeyVal("Rebounds", formatComma(careerReb))
            StatKeyVal("Assists", formatComma(careerAst))
            StatKeyVal("Badges", "$badgesEarned of $badgesTotal")
            StatKeyVal("Level", "$level (${hero.xp}/$xpNeed XP)")
            Spacer(Modifier.height(6.dp))
            OrangeLink("Timeline") {
                if (lg.pro) {
                    vm.stack.clear()
                    BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                    vm.select(Tab.CAREER)
                } else {
                    vm.push(Route.History(HistoryKind.TIMELINE))
                }
            }
        }
    }
}

@Composable
private fun CoachStatsColumns(vm: GameViewModel, lg: League, u: Team, teamOff: Int, teamDef: Int) {
    val gp = u.gp
    val ppg = if (gp > 0) u.totals.pts.toDouble() / gp else 0.0
    val oppPpg = if (gp > 0) u.opp.pts.toDouble() / gp else 0.0
    val rpg = if (gp > 0) u.totals.reb.toDouble() / gp else 0.0
    val apg = if (gp > 0) u.totals.ast.toDouble() / gp else 0.0
    val fgPct = if (u.totals.fga > 0) u.totals.fgm * 100.0 / u.totals.fga else 0.0
    val topScorer = lg.rosterOf(u).maxByOrNull { if (gp > 0) it.stats.ppg else it.ovr.toDouble() }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Team Averages", style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink)
            Spacer(Modifier.height(8.dp))
            StatKeyVal("Points", if (gp > 0) fmt1(ppg) else "—")
            StatKeyVal("Allowed", if (gp > 0) fmt1(oppPpg) else "—")
            StatKeyVal("Rebounds", if (gp > 0) fmt1(rpg) else "—")
            StatKeyVal("Assists", if (gp > 0) fmt1(apg) else "—")
            StatKeyVal("FG%", if (u.totals.fga > 0) "${fmt1(fgPct)}%" else "—")
            Spacer(Modifier.height(6.dp))
            OrangeLink("Roster") {
                vm.stack.clear()
                BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                vm.teamTab = 0
                vm.select(Tab.TEAM)
            }
        }
        Column(Modifier.weight(1f)) {
            Text("Season Profile", style = T.bodyB.copy(fontSize = 13.5.sp), color = P.ink)
            Spacer(Modifier.height(8.dp))
            StatKeyVal("Games", "$gp")
            StatKeyVal("Offense", "$teamOff")
            StatKeyVal("Defense", "$teamDef")
            if (!lg.pro) {
                StatKeyVal("NET Rank", if (gp > 0) "#${u.net}" else "—")
            } else {
                StatKeyVal("Power", "#${Rankings.powerRank(lg, u)}")
            }
            StatKeyVal("Security", "${lg.userCoach.security}%")
            topScorer?.let {
                StatKeyVal("Leader", if (gp > 0) "${it.short} (${fmt1(it.stats.ppg)})" else "${it.short} (${shown(it.ovr)})")
            }
            Spacer(Modifier.height(6.dp))
            OrangeLink("Timeline") {
                if (lg.pro) {
                    vm.stack.clear()
                    BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                    vm.select(Tab.CAREER)
                } else {
                    vm.push(Route.History(HistoryKind.TIMELINE))
                }
            }
        }
    }
}

@Composable
private fun StatKeyVal(label: String, value: String) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = P.ink.copy(alpha = 0.85f), fontWeight = FontWeight.Normal)) {
                append("$label: ")
            }
            withStyle(SpanStyle(color = P.accent, fontWeight = FontWeight.Medium)) {
                append(value)
            }
        },
        style = T.small.copy(fontSize = 12.5.sp, lineHeight = 20.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(vertical = 1.dp),
    )
}

@Composable
private fun OrangeLink(label: String, onClick: () -> Unit) {
    Text(
        "» $label",
        style = T.small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        color = P.accent,
        modifier = Modifier.clip(RoundedCornerShape(4.dp)).hoverClick(onClick).padding(vertical = 2.dp, horizontal = 2.dp),
    )
}

private fun buildFeedItems(vm: GameViewModel, lg: League, u: Team, hero: Player?): List<DesktopFeedItem> {
    val items = mutableListOf<DesktopFeedItem>()

    // 1. Recent user games (rivalry / win / loss)
    val recentGames = lg.games.filter { it.played && it.involves(u.id) }.sortedByDescending { it.day }
    val rivalGame = recentGames.firstOrNull { lg.rivalry(it) != null || (Rival.active(lg)?.let { _ -> Rival.isDuel(lg, it) } == true) }
    if (rivalGame != null) {
        val won = rivalGame.winner() == u.id
        val opp = lg.team(rivalGame.opp(u.id))
        val loc = if (rivalGame.home == u.id) "at home" else "on the road"
        val body = if (won) {
            "A statement ${rivalGame.scoreFor(u.id)}-${rivalGame.scoreAgainst(u.id)} rivalry win over ${opp.name} $loc."
        } else {
            "Dropped a heated ${rivalGame.scoreFor(u.id)}-${rivalGame.scoreAgainst(u.id)} rivalry clash against ${opp.name}."
        }
        items += DesktopFeedItem(FeedKind.RIVALRY, "Rivalry", body) { vm.push(Route.Box(rivalGame.id)) }
    }

    // 2. Top unlocked badge (player mode)
    if (hero != null) {
        val topBadge = Badges.of(lg, hero).firstOrNull()
        if (topBadge != null) {
            val (b, tier) = topBadge
            items += DesktopFeedItem(
                FeedKind.BADGE,
                "Badge",
                "You reached the threshold to unlock ${b.label} at ${Badges.TIERS[tier]}.",
            ) {
                vm.stack.clear()
                BigScreen.desktopView = BigScreen.DesktopSubView.BADGES
            }
        }
    }

    // 3. Shoe deal / NIL deal / Endorsement (Business)
    val road = lg.road
    if (hero != null && road != null) {
        val shoe = road.shoe
        if (shoe != null) {
            val yrs = (shoe.ends - shoe.start + 1).coerceAtLeast(1)
            val total = shoe.perYear * yrs
            items += DesktopFeedItem(
                FeedKind.BUSINESS,
                "Business",
                "A $yrs-season, ${Road.dollars(total)} endorsement deal with ${shoe.brand}.",
            ) {
                vm.stack.clear()
                BigScreen.desktopView = BigScreen.DesktopSubView.OFF_COURT
            }
        } else if (road.deal != com.nh.hoopscoach.game.NilDeal.NONE && road.dealBase > 0) {
            items += DesktopFeedItem(
                FeedKind.BUSINESS,
                "Business",
                "Signed a ${Road.dollars(road.dealBase)} NIL partnership (${road.deal.label}).",
            ) {
                vm.stack.clear()
                BigScreen.desktopView = BigScreen.DesktopSubView.OFF_COURT
            }
        }
    }

    // 4. Recent Win & recent Loss
    recentGames.firstOrNull { it.winner() == u.id && it.id != rivalGame?.id }?.let { g ->
        val opp = lg.team(g.opp(u.id))
        val loc = if (g.home == u.id) "at home against" else "on the road at"
        val margin = g.scoreFor(u.id) - g.scoreAgainst(u.id)
        val desc = when {
            margin >= 15 -> "Dominant ${g.scoreFor(u.id)}-${g.scoreAgainst(u.id)} blowout $loc ${opp.school}."
            margin <= 4 -> "Clutch ${g.scoreFor(u.id)}-${g.scoreAgainst(u.id)} finish $loc ${opp.school}."
            else -> "Balanced scoring effort $loc ${opp.school} (${g.scoreFor(u.id)}-${g.scoreAgainst(u.id)})."
        }
        items += DesktopFeedItem(FeedKind.WIN, "Win", desc) { vm.push(Route.Box(g.id)) }
    }
    recentGames.firstOrNull { it.winner() != u.id && it.id != rivalGame?.id }?.let { g ->
        val opp = lg.team(g.opp(u.id))
        val loc = if (g.home == u.id) "at home to" else "on the road in"
        val desc = "Tough ${g.scoreFor(u.id)}-${g.scoreAgainst(u.id)} loss $loc ${opp.school}."
        items += DesktopFeedItem(FeedKind.LOSS, "Loss", desc) { vm.push(Route.Box(g.id)) }
    }

    // 5. Mentor / Storyline / Timeline / News stories to round out 6 cards
    if (hero != null && hero.mentorId >= 0) {
        lg.playerOrNull(hero.mentorId)?.let { mentor ->
            items += DesktopFeedItem(
                FeedKind.STORY,
                "Mentor",
                "Working with veteran mentor ${mentor.name} on your game.",
            ) { vm.openPlayer(mentor.id) }
        }
    }

    val userTimeline = lg.timeline.filter { it.teamId == u.id || it.team2 == u.id || (hero != null && it.pid == hero.id) }
        .takeLast(4).reversed()
    for (ev in userTimeline) {
        if (items.size >= 6) break
        val kind = when (ev.type) {
            "title", "f4first", "perfect" -> FeedKind.BADGE
            "upset" -> FeedKind.RIVALRY
            else -> FeedKind.STORY
        }
        val tag = when (kind) {
            FeedKind.BADGE -> "Milestone"
            FeedKind.RIVALRY -> "Upset"
            else -> "Timeline"
        }
        items += DesktopFeedItem(kind, tag, ev.text.ifBlank { ev.title }) {
            if (lg.pro) {
                vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.CAREER)
            } else {
                vm.push(Route.History(HistoryKind.TIMELINE))
            }
        }
    }

    val userNews = lg.news.withIndex()
        .filter { (_, n) -> n.season == lg.season && (n.mine || n.teamId == u.id || (hero != null && n.pid == hero.id)) }
        .takeLast(6).reversed()
    for ((idx, n) in userNews) {
        if (items.size >= 6) break
        val kind = when {
            n.rivalry -> FeedKind.RIVALRY
            n.kind == "award" -> FeedKind.BADGE
            else -> FeedKind.STORY
        }
        val tag = when (kind) {
            FeedKind.RIVALRY -> "Rivalry"
            FeedKind.BADGE -> "Honor"
            else -> "Headline"
        }
        items += DesktopFeedItem(kind, tag, n.text) { vm.push(Route.Article(idx)) }
    }

    // Fallback: general league news if early in the season
    if (items.size < 6) {
        val general = lg.news.withIndex().filter { (_, n) -> n.season == lg.season }.takeLast(6).reversed()
        for ((idx, n) in general) {
            if (items.size >= 6) break
            if (items.none { it.body == n.text }) {
                items += DesktopFeedItem(FeedKind.STORY, "League", n.text) { vm.push(Route.Article(idx)) }
            }
        }
    }

    return items.take(6)
}

@Composable
private fun FeedCard(item: DesktopFeedItem, modifier: Modifier = Modifier) {
    val (headerBg, pillBg, pillFg, icon) = when (item.kind) {
        FeedKind.RIVALRY -> Quad(
            if (P.dark) Color(0xFF281D18) else Color(0xFFFEECE2),
            if (P.dark) Color(0xFF47281B) else Color(0xFFFCD9C4),
            Color(0xFFF08843),
            DashIcons.Flame,
        )
        FeedKind.BADGE -> Quad(
            if (P.dark) Color(0xFF262217) else Color(0xFFFEF6DF),
            if (P.dark) Color(0xFF423819) else Color(0xFFFAEAB3),
            Color(0xFFE5B53B),
            GameIcons.Medal,
        )
        FeedKind.BUSINESS -> Quad(
            if (P.dark) Color(0xFF251E19) else Color(0xFFFDF0E6),
            if (P.dark) Color(0xFF422C1C) else Color(0xFFF7D9C0),
            Color(0xFFE68A47),
            DashIcons.Tag,
        )
        FeedKind.WIN -> Quad(
            if (P.dark) Color(0xFF16241D) else Color(0xFFE6F7EE),
            if (P.dark) Color(0xFF1E3E2F) else Color(0xFFC2ECD7),
            Color(0xFF34D399),
            DashIcons.Check,
        )
        FeedKind.LOSS -> Quad(
            if (P.dark) Color(0xFF26181A) else Color(0xFFFCE8EA),
            if (P.dark) Color(0xFF452126) else Color(0xFFF8C7CD),
            Color(0xFFEF6A6A),
            DashIcons.Cross,
        )
        FeedKind.STORY -> Quad(
            if (P.dark) Color(0xFF172329) else Color(0xFFE6F3F8),
            if (P.dark) Color(0xFF1E3A47) else Color(0xFFC3E4F2),
            Color(0xFF38BDF8),
            DashIcons.Question,
        )
    }

    val shape = RoundedCornerShape(9.dp)
    Column(
        modifier.heightIn(min = 108.dp)
            .clip(shape)
            .background(P.surface)
            .border(1.dp, P.line, shape)
            .hoverClick(item.onClick),
    ) {
        // Colored header strip with left icon + right pill
        Row(
            Modifier.fillMaxWidth().background(headerBg).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = pillFg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(4.dp)).background(pillBg).padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    item.tag,
                    style = T.label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
                    color = pillFg,
                    maxLines = 1,
                )
            }
        }
        // Narrative body
        Text(
            item.body,
            style = T.small.copy(fontSize = 12.sp, lineHeight = 16.5.sp),
            color = P.ink.copy(alpha = 0.88f),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/** Dedicated PC sidebar view: Player Badges & Progression. */
@Composable
fun DesktopBadgesScreen(vm: GameViewModel, lg: League) {
    val hero = lg.hero
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item {
                ScreenHeader(
                    if (lg.pro) "Pro Season ${lg.season}" else "Season ${lg.season}",
                    "Badges",
                    if (hero != null) "${hero.name} · ${Badges.of(lg, hero).size} of ${Badge.entries.size} unlocked"
                    else "Player badge progression",
                )
            }
            if (hero != null) {
                item { BadgesPanel(vm, lg, hero) }
            } else {
                item { Empty("Badges are earned in Player Mode.") }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        com.nh.hoopscoach.PlatformLazyVerticalScrollbar(
            listState,
            Modifier.align(Alignment.CenterEnd).padding(end = 2.dp, top = 6.dp, bottom = 6.dp),
        )
    }
}

/** Dedicated PC sidebar view: Off-Court & Decisions Hub (Player Mode — both Pro & College). */
@Composable
fun DesktopOffCourtScreen(vm: GameViewModel, lg: League) {
    val u = lg.user
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item {
                ScreenHeader(
                    "${lg.season} · ${u.name}",
                    "Off-Court & Decisions",
                    "Press conferences, off-court life, endorsements, shoe deal, rival & inbox",
                ) {
                    SmallButton("Social feed") { vm.push(Route.Social) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1.15f)) {
                        PlayerInbox(vm, lg, press = true)
                        if (lg.pro) ShoePanel(lg)
                        TvCard(vm, lg)
                        StorylinesPanel(vm, lg)
                    }
                    Column(Modifier.weight(1f)) {
                        HeroMedicalCard(vm, lg)
                        ShootaroundCard(vm, lg)
                        RivalTodayCard(vm, lg)
                        if (lg.lineage.isNotEmpty()) LegacyCard(vm, lg)
                        if (lg.road?.feed?.isNotEmpty() == true) SocialStrip(vm, lg)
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

// ---------- Existing Desktop Data Tables & Sidebar Hub Screens (harmonized with obsidian theme) ----------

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
    width: Dp,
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
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.clip(shape)
            .background(c.copy(alpha = if (bold) 0.16f else 0.09f))
            .border(1.dp, c.copy(alpha = if (bold) 0.4f else 0.22f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$value",
            style = if (bold) T.numSm.copy(fontSize = 14.sp) else T.bodyB.copy(fontSize = 12.sp),
            color = c,
            maxLines = 1,
        )
    }
}

private fun fmt1(v: Double): String {
    val tenths = kotlin.math.round(v * 10.0).toInt()
    return "${tenths / 10}.${kotlin.math.abs(tenths % 10)}"
}

/** Dedicated PC sidebar tab: Coach Desk (Decisions, Goals, Binder, Campus Events & Compliance). */
@Composable
fun DesktopOfficeScreen(vm: GameViewModel, lg: League) {
    val u = lg.user
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            item {
                ScreenHeader(
                    "Season ${lg.season} · ${u.name}",
                    "Coach Desk",
                    "Front-office decisions, season goals, binder, events & injury report",
                ) {
                    TeamBadge(u, 44.dp)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1.15f)) {
                        CoachDeskCards(vm, lg)
                        GoalsCard(lg)
                        if (!lg.pro) NcaaCaseCard(vm, lg)
                        TitleDefenseCard(lg)
                    }
                    Column(Modifier.weight(1f)) {
                        BinderTodayCard(vm, lg)
                        if (!lg.pro) {
                            MidnightMadnessCard(vm, lg)
                            SummerTourCard(vm, lg)
                        }
                        InjuryReport(vm, lg, u)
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
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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
                        if (lg.pro) NbaPreviewCard(vm, lg) else PreviewCard(vm, lg)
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
    Box(Modifier.fillMaxSize()) {
        androidx.compose.foundation.lazy.LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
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
