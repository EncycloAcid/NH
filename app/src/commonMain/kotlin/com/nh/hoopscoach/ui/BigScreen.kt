package com.nh.hoopscoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nh.hoopscoach.PlatformVerticalScrollbar
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.NbaCoach
import com.nh.hoopscoach.game.OllamaConfig
import com.nh.hoopscoach.game.Phase
import com.nh.hoopscoach.game.ProLeague
import com.nh.hoopscoach.game.ProSeason
import com.nh.hoopscoach.game.Ratings
import com.nh.hoopscoach.game.Schedule
import com.nh.hoopscoach.game.Season
import com.nh.hoopscoach.game.Tactics
import com.nh.hoopscoach.game.WebNode

/**
 * Minimal obsidian & warm-orange PC desktop application shell:
 * - Full-height left sidebar: OVR ring + profile + level/season progress bar, clean collapsible
 *   navigation sections (`PLAYER`/`TEAM`, `SEASON`, `CAREER`/`OFFICE`, `MORE`) with active orange
 *   pill and pending-decision dot, plus a sticky Record / Streak footer.
 * - Full-height right workspace: Top recent-games scoreboard ticker strip (color-coded W/L boxes +
 *   discreet utility icons), main 3-column dashboard / views, and optional collapsible League Desk.
 */
object BigScreen {
    /** From this width the desktop shell replaces the phone bottom bar. */
    val WIDE = 900.dp
    /** From this width the collapsible right League Desk can be opened. */
    val WIDEST = 1180.dp
    /** Generous desktop workspace max width so PC monitors have no wasted margins. */
    val CONTENT = 1480.dp
    /** Form modal / new career card width on desktop. */
    val FORM = 680.dp
    val SIDEBAR = 224.dp
    val PANEL = 310.dp

    /** Dedicated PC sidebar sub-views. */
    enum class DesktopSubView { NONE, BADGES, OFF_COURT, OFFICE, MEDIA, WATCHLIST }

    /** Active PC sidebar sub-view (NONE shows the standard tab / Dashboard). */
    var desktopView by mutableStateOf(DesktopSubView.NONE)

    /** Whether the PC keyboard-shortcuts overlay is open (toggled by F1 or the header button). */
    var showShortcuts by mutableStateOf(false)

    /** Whether the PC Quick Jump Command Palette is open (toggled by Ctrl+K or the Search button). */
    var showCommandPalette by mutableStateOf(false)

    /** Right League Desk defaults closed so the main screen stays uncluttered. */
    var showRightDesk by mutableStateOf(false)
}

/** Line icons for subtle desktop utility controls. */
private object SideIcons {
    private fun line(name: String, d: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()

    val Search = line("search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z M20 20l-4.2-4.2")
    val Sun = line("sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4")
    val Moon = line("moon", "M20.5 14.5A8.5 8.5 0 0 1 9.5 3.5a8.5 8.5 0 1 0 11 11z")
    val Save = line("save", "M5 4h11l3 3v13H5z M8 4v5h7V4 M8 20v-6h8v6")
    val Keys = line("keys", "M3.5 7.5h17v9h-17z M7 10.5h.5 M10 10.5h.5 M13 10.5h.5 M16 10.5h.5 M8 13.5h8")
    val PanelRight = line("panelRight", "M4 5h16v14H4z M14.5 5v14")
}

/** A tab's name as this kind of career calls it. */
@Composable
internal fun tabLabel(vm: GameViewModel, t: Tab): String =
    if (t == Tab.RECRUIT && vm.league?.let { NbaCoach.active(it) } == true) "Trades"
    else if (t == Tab.RECRUIT && vm.league?.playerMode == true) "Me" else t.label

@Composable
internal fun BigScreenShell(vm: GameViewModel, lg: League, wide: Boolean) {
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val isFlowOnDashboard = vm.tab == Tab.TODAY && (lg.phase == Phase.WRAP_UP || lg.phase == Phase.OFFSEASON || lg.road?.ended == true)
    val onDashboard = vm.stack.isEmpty() && BigScreen.desktopView == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TODAY &&
        !isFlowOnDashboard && (lg.pro || lg.phase == Phase.REGULAR)

    Row(Modifier.fillMaxSize().background(P.bg)) {
        // ---------- Full-Height Left Sidebar ----------
        DesktopSidebar(vm, lg)
        Box(Modifier.width(1.dp).fillMaxHeight().background(P.line))

        // ---------- Right Main Area (Top Game Ticker + Workspace) ----------
        Column(Modifier.weight(1f).fillMaxHeight().background(P.bg)) {
            DesktopRecentGamesTicker(vm, lg, canShowDesk = wide)
            Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))

            // On non-Dashboard tabs/subviews during an active season, show a compact action bar so
            // simulating / playing is still 1 click (and keyboard shortcuts stay wired).
            if (vm.stack.isEmpty() && !onDashboard && !isFlowOnDashboard) {
                DesktopCompactSimStrip(vm, lg)
                Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = BigScreen.CONTENT).fillMaxSize()) {
                    if (vm.stack.isEmpty() && BigScreen.desktopView != BigScreen.DesktopSubView.NONE) {
                        when (BigScreen.desktopView) {
                            BigScreen.DesktopSubView.BADGES -> DesktopBadgesScreen(vm, lg)
                            BigScreen.DesktopSubView.OFF_COURT -> DesktopOffCourtScreen(vm, lg)
                            BigScreen.DesktopSubView.OFFICE -> DesktopOfficeScreen(vm, lg)
                            BigScreen.DesktopSubView.MEDIA -> DesktopMediaScreen(vm, lg)
                            BigScreen.DesktopSubView.WATCHLIST -> DesktopWatchlistScreen(vm, lg)
                            BigScreen.DesktopSubView.NONE -> Screens(vm, lg, Modifier.fillMaxSize())
                        }
                    } else {
                        Screens(vm, lg, Modifier.fillMaxSize())
                    }
                }
            }
        }

        if (wide && BigScreen.showRightDesk) {
            Box(Modifier.width(1.dp).fillMaxHeight().background(P.line))
            LeaguePanel(vm, lg)
        }
    }

    if (BigScreen.showShortcuts) {
        ShortcutsDialog { BigScreen.showShortcuts = false }
    }
    if (BigScreen.showCommandPalette) {
        CommandPaletteDialog(vm, lg) { BigScreen.showCommandPalette = false }
    }
}

/**
 * Top scoreboard ticker strip aligned with the sidebar profile header:
 * displays recent played games as color-coded W/L result boxes (clicking opens box score),
 * plus discreet utility icon buttons on the far right.
 */
@Composable
private fun DesktopRecentGamesTicker(vm: GameViewModel, lg: League, canShowDesk: Boolean) {
    val u = lg.user
    val pc = com.nh.hoopscoach.SaveTransfer.host != null
    val darkNow = P.dark
    val recent = lg.games.filter { it.played && it.involves(u.id) }.sortedByDescending { it.day }.take(6).reversed()
    val upcoming = if (recent.isEmpty()) {
        lg.games.filter { !it.played && it.involves(u.id) }.sortedBy { it.day }.take(5)
    } else emptyList()
    val (_, _, aiState) = aiStatusSummary(lg.ollama)
    val aiDot = when (aiState) {
        2 -> P.good
        1 -> P.warn
        else -> P.faint
    }

    Row(
        Modifier.fillMaxWidth().height(88.dp).background(P.bg)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (recent.isNotEmpty()) {
                recent.forEach { g ->
                    val won = g.winner() == u.id
                    val opp = lg.team(g.opp(u.id))
                    val myScore = g.scoreFor(u.id)
                    val oppScore = g.scoreAgainst(u.id)
                    val bg = if (won) {
                        if (P.dark) Color(0xFF15251E) else Color(0xFFE8F7EF)
                    } else {
                        if (P.dark) Color(0xFF27171A) else Color(0xFFFDEBED)
                    }
                    val border = if (won) {
                        if (P.dark) Color(0xFF234B39) else Color(0xFFB5E3CB)
                    } else {
                        if (P.dark) Color(0xFF4D232A) else Color(0xFFF5BEC4)
                    }
                    val shape = RoundedCornerShape(7.dp)
                    Column(
                        Modifier.width(124.dp).clip(shape)
                            .background(bg)
                            .border(1.dp, border, shape)
                            .hoverClick({ vm.push(Route.Box(g.id)) })
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                u.abbr,
                                style = T.label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
                                color = if (won) P.good else P.sub,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                "$myScore",
                                style = T.bodyB.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = if (won) P.good else P.sub,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                opp.abbr,
                                style = T.label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
                                color = if (!won) P.bad else P.ink.copy(alpha = 0.78f),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            Text(
                                "$oppScore",
                                style = T.bodyB.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                color = if (!won) P.bad else P.ink.copy(alpha = 0.78f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else if (upcoming.isNotEmpty()) {
                upcoming.forEach { g ->
                    val opp = lg.team(g.opp(u.id))
                    val loc = if (g.home == u.id || g.neutral) "vs" else "@"
                    val shape = RoundedCornerShape(7.dp)
                    Column(
                        Modifier.width(124.dp).clip(shape)
                            .background(P.surface)
                            .border(1.dp, P.line, shape)
                            .hoverClick({ vm.push(Route.TeamPage(opp.id)) })
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(u.abbr, style = T.label.copy(fontSize = 10.5.sp), color = P.ink, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("UP", style = T.label.copy(fontSize = 9.sp), color = P.faint)
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("$loc ${opp.abbr}", style = T.label.copy(fontSize = 10.5.sp), color = P.sub, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("D${g.day}", style = T.small.copy(fontSize = 10.5.sp), color = P.faint)
                        }
                    }
                }
            } else {
                Text(
                    "Season ${lg.season} · ${if (lg.pro) proPhase(lg) else Season.statusLine(lg)}",
                    style = T.small.copy(fontSize = 12.5.sp),
                    color = P.sub,
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        // Quiet utility icons on the far right (Quick Jump, AI status, Theme, Save, Shortcuts, Desk)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pc) {
                TickerIconBtn(SideIcons.Search, "Quick Jump (Ctrl+K)") { BigScreen.showCommandPalette = true }
            }
            // Minimal AI status indicator clicking to Settings & AI
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(7.dp))
                    .background(P.surface)
                    .border(1.dp, P.line, RoundedCornerShape(7.dp))
                    .hoverClick({ vm.push(Route.Settings) }),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(aiDot))
            }
            if (pc) {
                TickerIconBtn(if (darkNow) SideIcons.Sun else SideIcons.Moon, "Toggle theme (Ctrl+D)") {
                    ThemePref.cycle(darkNow)
                    vm.toast("Theme: ${ThemePref.mode.label}")
                }
                TickerIconBtn(SideIcons.Save, "Save dynasty (Ctrl+S)") {
                    vm.saveSoon()
                    vm.toast("Saved")
                }
                TickerIconBtn(SideIcons.Keys, "Keyboard shortcuts (F1)") {
                    BigScreen.showShortcuts = true
                }
                if (canShowDesk) {
                    TickerIconBtn(SideIcons.PanelRight, "Toggle League Desk", active = BigScreen.showRightDesk) {
                        BigScreen.showRightDesk = !BigScreen.showRightDesk
                    }
                }
            }
        }
    }
}

@Composable
private fun TickerIconBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier.size(30.dp).clip(shape)
            .background(if (active) P.accentSoft else P.surface)
            .border(1.dp, if (active) P.accent.copy(alpha = 0.45f) else P.line, shape)
            .hoverClick(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (active) P.accent else P.sub, modifier = Modifier.size(14.dp))
    }
}

/** Slim action strip shown on non-Dashboard tabs so simming and keyboard shortcuts stay available. */
@Composable
private fun DesktopCompactSimStrip(vm: GameViewModel, lg: League) {
    val u = lg.user
    val game = Season.userGameToday(lg)
    var menu by remember { mutableStateOf(false) }
    val offseason = lg.phase == Phase.WRAP_UP || lg.phase == Phase.OFFSEASON
    SideEffect {
        val hasMoreReg = lg.phase == Phase.REGULAR && lg.games.any {
            !it.played && it.involves(lg.userTeamId) && (lg.pro || it.day <= Schedule.REG_DAYS)
        }
        vm.keyPrimary = when {
            offseason -> { -> vm.select(Tab.TODAY) }
            game != null -> { -> vm.startLive() }
            hasMoreReg -> { -> vm.simToNextGame() }
            else -> { -> vm.simDay() }
        }
        vm.keySim = if (offseason) null else { -> vm.simDay() }
    }
    DisposableEffect(Unit) { onDispose { vm.keyPrimary = null; vm.keySim = null } }

    Row(
        Modifier.fillMaxWidth().background(P.surface.copy(alpha = 0.55f))
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (game != null) {
            val opp = lg.team(game.opp(u.id))
            val loc = if (game.home == u.id || game.neutral) "vs" else "@"
            Text(
                "Next: $loc ${if (lg.pro) opp.name else opp.school} (${opp.record})",
                style = T.bodyB.copy(fontSize = 13.sp),
                color = P.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                if (lg.pro) proPhase(lg) else Season.statusLine(lg),
                style = T.small.copy(fontSize = 12.5.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (game != null) {
                DashboardActionButton("Play live", showPlayIcon = false) { vm.startLive() }
            }
            DashboardActionButton("Simulate next game", showPlayIcon = true) {
                when {
                    game != null -> vm.simDay()
                    lg.phase == Phase.REGULAR && lg.games.any { !it.played && it.involves(u.id) && (lg.pro || it.day <= Schedule.REG_DAYS) } -> vm.simToNextGame()
                    else -> vm.simDay()
                }
            }
            Box {
                val shape = RoundedCornerShape(7.dp)
                Box(
                    Modifier.size(34.dp).clip(shape)
                        .background(if (menu) P.accentSoft else P.surface2)
                        .border(1.dp, P.line, shape)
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

/**
 * Full-height left sidebar matching the target mockup:
 * - Top: OVR ring + Name/Team + Level/Season thin orange progress bar.
 * - Middle: Clean collapsible groups (`PLAYER`/`TEAM`, `SEASON`, `CAREER`/`OFFICE`, `MORE`)
 *   with warm orange active pill and pending-decisions orange indicator dot.
 * - Bottom: Sticky `Record` / `Streak` footer.
 */
@Composable
private fun DesktopSidebar(vm: GameViewModel, lg: League) {
    val u = lg.user
    val isNbaCoach = NbaCoach.active(lg)
    val isPlayer = lg.playerMode && !isNbaCoach && lg.hero != null
    val hero = if (isPlayer) lg.hero else null
    val scroll = rememberScrollState()
    val pendingCount = desktopPendingDecisions(lg).size

    var group1Open by remember { mutableStateOf(true) }
    var group2Open by remember { mutableStateOf(true) }
    var group3Open by remember { mutableStateOf(true) }
    var moreOpen by remember { mutableStateOf(false) }

    Column(Modifier.width(BigScreen.SIDEBAR).fillMaxHeight().background(P.surface)) {
        // ---------- Top Profile Header ----------
        Column(
            Modifier.fillMaxWidth().height(88.dp).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ringVal = if (hero != null) shown(hero.ovr) else Tactics.teamRating(lg, u)
                val ringColor = if (ringVal >= 70) P.gold else P.accent
                DesktopOvrRing(
                    value = ringVal,
                    size = 40.dp,
                    ringColor = ringColor,
                    onClick = {
                        if (hero != null) vm.openPlayer(hero.id) else vm.push(Route.TeamPage(u.id))
                    },
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (hero != null) hero.name else (if (lg.pro) u.name else u.school),
                        style = T.bodyB.copy(fontSize = 13.5.sp),
                        color = P.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (hero != null) u.name else "Coach ${lg.userCoach.name}",
                        style = T.small.copy(fontSize = 11.5.sp),
                        color = P.sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Level / Season thin orange progress bar
            val leftLabel: String
            val rightLabel: String
            val progressFrac: Float
            if (hero != null) {
                val need = Ratings.xpNeeded()
                leftLabel = "Level ${hero.careerLevels + 1}"
                rightLabel = "${hero.xp} / $need"
                progressFrac = (hero.xp.toFloat() / need.coerceAtLeast(1)).coerceIn(0f, 1f)
            } else {
                val total = if (lg.pro) ProLeague.seasonGames(lg) else Schedule.REG_DAYS
                leftLabel = "Season ${lg.season}"
                rightLabel = "${u.gp} / $total"
                progressFrac = (u.gp.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(leftLabel, style = T.small.copy(fontSize = 11.sp), color = P.sub, modifier = Modifier.weight(1f))
                Text(rightLabel, style = T.small.copy(fontSize = 10.5.sp), color = P.faint)
            }
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(P.line),
            ) {
                Box(
                    Modifier.fillMaxWidth(progressFrac.coerceAtLeast(0.03f)).height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp)).background(P.accent),
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))

        // ---------- Scrollable Clean Navigation Groups ----------
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = 10.dp)) {
                val noRoute = vm.stack.isEmpty()
                val curRoute = vm.stack.lastOrNull()
                val curSub = BigScreen.desktopView

                if (isPlayer) {
                    SidebarGroupHeading("PLAYER", group1Open) { group1Open = !group1Open }
                    if (group1Open) {
                        SidebarLink(
                            "Dashboard",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TODAY,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.TODAY)
                        }
                        SidebarLink(
                            "Attributes",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.RECRUIT,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.meTab = 0; vm.select(Tab.RECRUIT)
                        }
                        SidebarLink(
                            "Badges",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.BADGES,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.BADGES
                        }
                    }

                    SidebarGroupHeading("SEASON", group2Open) { group2Open = !group2Open }
                    if (group2Open) {
                        SidebarLink(
                            "Schedule",
                            selected = curRoute is Route.Schedule && curRoute.teamId == u.id,
                        ) {
                            BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                            vm.stack.clear()
                            vm.push(Route.Schedule(u.id))
                        }
                        SidebarLink(
                            "Standings",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.LEAGUE,
                        ) {
                            vm.stack.clear()
                            BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                            vm.leagueConf = u.confId
                            vm.leagueTab = if (lg.pro) 0 else 1
                            vm.select(Tab.LEAGUE)
                        }
                        SidebarLink(
                            "Roster",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TEAM,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.teamTab = 0; vm.select(Tab.TEAM)
                        }
                    }

                    SidebarGroupHeading("CAREER", group3Open) { group3Open = !group3Open }
                    if (group3Open) {
                        SidebarLink(
                            "Timeline",
                            selected = (noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.CAREER) ||
                                (curRoute is Route.History && curRoute.kind == HistoryKind.TIMELINE),
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.CAREER)
                        }
                        SidebarLink(
                            "Off-Court",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.OFF_COURT,
                            badgeDot = pendingCount > 0,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.OFF_COURT
                        }
                        SidebarLink(
                            "Media & Buzz",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.MEDIA,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.MEDIA
                        }
                    }
                } else {
                    // Coach Mode (College Coach or NBA Coach)
                    SidebarGroupHeading("TEAM", group1Open) { group1Open = !group1Open }
                    if (group1Open) {
                        SidebarLink(
                            "Dashboard",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TODAY,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.TODAY)
                        }
                        SidebarLink(
                            "Roster",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TEAM && vm.teamTab == 0,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.teamTab = 0; vm.select(Tab.TEAM)
                        }
                        SidebarLink(
                            "Lineup",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.TEAM && vm.teamTab == 1,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.teamTab = 1; vm.select(Tab.TEAM)
                        }
                        SidebarLink(
                            if (isNbaCoach) "Trades" else "Recruiting",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.RECRUIT,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.RECRUIT)
                        }
                    }

                    SidebarGroupHeading("SEASON", group2Open) { group2Open = !group2Open }
                    if (group2Open) {
                        SidebarLink(
                            "Schedule",
                            selected = curRoute is Route.Schedule && curRoute.teamId == u.id,
                        ) {
                            BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                            vm.stack.clear()
                            vm.push(Route.Schedule(u.id))
                        }
                        SidebarLink(
                            "Standings",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.LEAGUE,
                        ) {
                            vm.stack.clear()
                            BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                            vm.leagueConf = u.confId
                            vm.leagueTab = if (lg.pro) 0 else 1
                            vm.select(Tab.LEAGUE)
                        }
                        if (!lg.pro) {
                            SidebarLink(
                                "Calendar",
                                selected = curRoute == Route.Calendar,
                            ) {
                                BigScreen.desktopView = BigScreen.DesktopSubView.NONE
                                vm.push(Route.Calendar)
                            }
                        }
                    }

                    SidebarGroupHeading("CAREER", group3Open) { group3Open = !group3Open }
                    if (group3Open) {
                        SidebarLink(
                            "Timeline",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.NONE && vm.tab == Tab.CAREER,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.CAREER)
                        }
                        SidebarLink(
                            "Coach Desk",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.OFFICE,
                            badgeDot = pendingCount > 0,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.OFFICE
                        }
                        SidebarLink(
                            "Media & Buzz",
                            selected = noRoute && curSub == BigScreen.DesktopSubView.MEDIA,
                        ) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.MEDIA
                        }
                    }
                }

                SidebarGroupHeading("MORE", moreOpen) { moreOpen = !moreOpen }
                if (moreOpen) {
                    if (!lg.pro) {
                        SidebarLink("Watchlist", selected = noRoute && curSub == BigScreen.DesktopSubView.WATCHLIST) {
                            vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.WATCHLIST
                        }
                    }
                    SidebarLink("News", selected = curRoute == Route.News) { vm.push(Route.News) }
                    SidebarLink("Explore", selected = curRoute == Route.Explore) { vm.push(Route.Explore) }
                    SidebarLink("Settings & AI", selected = curRoute == Route.Settings) { vm.push(Route.Settings) }
                }

                if (vm.stack.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    SidebarLink("← Back", selected = false, tint = P.accent) { vm.back() }
                }
            }
            PlatformVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 6.dp, bottom = 6.dp))
        }

        // ---------- Sticky Record / Streak Footer ----------
        Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Record", style = T.small.copy(fontSize = 10.5.sp), color = P.faint)
                Spacer(Modifier.height(1.dp))
                Text("${u.w}-${u.l}", style = T.bodyB.copy(fontSize = 13.sp), color = P.ink)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Streak", style = T.small.copy(fontSize = 10.5.sp), color = P.faint)
                Spacer(Modifier.height(1.dp))
                val sTxt = when {
                    u.streak > 0 -> "W${u.streak}"
                    u.streak < 0 -> "L${-u.streak}"
                    else -> "—"
                }
                val sClr = when {
                    u.streak > 0 -> P.good
                    u.streak < 0 -> P.bad
                    else -> P.sub
                }
                Text(sTxt, style = T.bodyB.copy(fontSize = 13.sp), color = sClr)
            }
        }
    }
}

@Composable
private fun SidebarGroupHeading(title: String, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .hoverClick(onToggle)
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${if (open) "▾" else "▸"}  $title",
            style = T.label.copy(fontSize = 10.sp, letterSpacing = 1.sp),
            color = P.faint,
        )
    }
}

@Composable
private fun SidebarLink(
    label: String,
    selected: Boolean,
    badgeDot: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(7.dp)
    val activeBg = if (selected) {
        if (P.dark) {
            Modifier.background(
                Brush.horizontalGradient(listOf(Color(0xFF422618), Color(0xFF281D18))),
            )
        } else {
            Modifier.background(P.accentSoft)
        }
    } else Modifier
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 1.5.dp).fillMaxWidth()
            .clip(shape)
            .then(activeBg)
            .hoverClick(onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = T.bodyB.copy(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = tint ?: if (selected) P.accent else P.ink.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badgeDot) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(P.accent))
        }
    }
}

/** Compact keyboard keycap badge (used in Shortcuts dialog & Command Palette). */
@Composable
private fun KeyCap(key: String) {
    Box(
        Modifier.clip(RoundedCornerShape(5.dp))
            .background(P.bg.copy(alpha = 0.85f))
            .border(1.dp, P.line, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(key, style = T.small.copy(fontSize = 10.sp), color = P.faint, maxLines = 1)
    }
}

/** Summarize whether AI is ready, needs setup, or is turned off. */
private fun aiStatusSummary(cfg: OllamaConfig): Triple<String, String, Int> {
    if (!cfg.enabled) return Triple("AI Off", "Set up Gemini, Ollama & more", 0)
    val p = cfg.provider.lowercase()
    val configured = when (p) {
        "google" -> cfg.isGoogleSignedIn
        "openai" -> cfg.isOpenAiSignedIn
        "anthropic" -> cfg.isAnthropicSignedIn
        "groq" -> cfg.isGroqSignedIn
        "deepseek" -> cfg.isDeepseekSignedIn
        "openrouter" -> cfg.isOpenRouterSignedIn
        "cerebras" -> cfg.isCerebrasSignedIn
        "mistral" -> cfg.isMistralSignedIn
        "nano" -> com.nh.hoopscoach.game.OnDeviceAi.ready
        else -> cfg.host.isNotBlank()
    }
    return if (configured) {
        Triple("AI · ${cfg.providerDisplayName}", cfg.activeModelName.ifBlank { "Ready" }, 2)
    } else {
        Triple("AI · Setup", "Add key or configure", 1)
    }
}

/**
 * Optional collapsible Live League Desk on the right side of the PC window:
 * today's headlines, rankings, and conference standings.
 */
@Composable
private fun LeaguePanel(vm: GameViewModel, lg: League) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    Column(Modifier.width(BigScreen.PANEL).fillMaxHeight().background(P.surface)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("LEAGUE DESK", style = T.label.copy(fontSize = 10.5.sp, letterSpacing = 1.2.sp), color = P.sub, modifier = Modifier.weight(1f))
            Text("${lg.teams.size} teams", style = T.small.copy(fontSize = 11.sp), color = P.faint)
        }
        Segmented(listOf("News", if (lg.pro) "Best" else "Top 25", "Standings"), tab, { tab = it })
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
        Box(Modifier.weight(1f).fillMaxWidth().background(P.bg)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 18.dp)) {
                when (tab) {
                    0 -> {
                        val news = lg.news.filter { it.season == lg.season }.takeLast(14).reversed()
                        Section("Headlines", action = "All news", onAction = { vm.push(Route.News) })
                        if (news.isEmpty()) Empty("No stories yet this season.")
                        else GroupList(news, inset = 34.dp) { n -> HeadlineRow(vm, lg, n) }
                    }
                    1 -> {
                        val ranked = if (lg.pro) lg.teams.sortedByDescending { it.winPct }.take(25)
                        else lg.teams.filter { it.ap in 1..25 }.sortedBy { it.ap }
                        Section(if (lg.pro) "Best records" else "AP Top 25", action = "League", onAction = { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.LEAGUE) })
                        if (ranked.isEmpty()) Empty("Rankings come out once games are played.")
                        else GroupList(ranked) { t -> TeamLine(vm, lg, if (lg.pro) "${ranked.indexOf(t) + 1}" else "${t.ap}", t, "${t.w}-${t.l}") }
                    }
                    else -> {
                        val u = lg.user
                        val table = if (lg.pro) ProSeason.standings(lg, u.confId) else Season.standings(lg, u.confId)
                        val confName = runCatching { if (lg.pro) "Conference" else lg.conf(u.confId).name }.getOrDefault("Conference")
                        Section(confName, action = "League", onAction = { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.NONE; vm.select(Tab.LEAGUE) })
                        if (table.isEmpty()) Empty("No standings yet.")
                        else GroupList(table) { t ->
                            TeamLine(vm, lg, "${table.indexOf(t) + 1}", t, if (lg.pro) "${t.w}-${t.l}" else "${t.cw}-${t.cl}", sub = if (lg.pro) null else "${t.w}-${t.l}")
                        }
                    }
                }
            }
            PlatformVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 6.dp, bottom = 6.dp))
        }
    }
}

@Composable
private fun TeamLine(vm: GameViewModel, lg: League, rank: String, t: com.nh.hoopscoach.game.Team, record: String, sub: String? = null) {
    val me = t.id == lg.userTeamId
    ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }, modifier = if (me) Modifier.background(P.accentSoft.copy(alpha = 0.65f)) else Modifier) {
        Text(rank, style = T.numSm, color = if (me) P.accent else P.sub, modifier = Modifier.width(30.dp))
        TeamBadge(t, 28.dp)
        Spacer(Modifier.width(10.dp))
        Text(if (lg.pro) t.name else t.school, style = T.bodyB, color = if (me) P.accent else P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(record, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink)
            if (sub != null) Text(sub, style = T.small, color = P.faint)
        }
    }
}

/**
 * PC Quick Jump Command Palette (Ctrl+K): instant search across all teams, players, coaches,
 * and quick desktop actions.
 */
@Composable
private fun CommandPaletteDialog(vm: GameViewModel, lg: League, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val q = query.trim()
    val darkNow = P.dark
    val isPlayer = lg.playerMode && !NbaCoach.active(lg)
    val quickActions = remember(lg.pro, lg.phase, isPlayer, darkNow) {
        buildList {
            if (isPlayer) {
                add(Triple("Badges", "View unlocked badges and progression", { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.BADGES }))
                add(Triple("Off-Court & Decisions", "Press conference, off-court life, shoe deal & inbox", { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.OFF_COURT }))
            } else {
                add(Triple("Coach Desk", "Decisions, season goals, binder, events & compliance", { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.OFFICE }))
            }
            add(Triple("Media & Buzz", "Dispatch, storylines, TV, pick'em, Top 10 & headlines", { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.MEDIA }))
            if (!lg.pro) add(Triple("Watchlist", "Conference race, followed teams & rivalries", { vm.stack.clear(); BigScreen.desktopView = BigScreen.DesktopSubView.WATCHLIST }))
            add(Triple("Settings & AI Provider", "Configure Gemini, Ollama, ChatGPT, saves", { vm.push(Route.Settings) }))
            if (!lg.pro) add(Triple("Season Calendar", "View schedule and upcoming dates", { vm.push(Route.Calendar) }))
            add(Triple("League News", "All headlines and AI stories", { vm.push(Route.News) }))
            add(Triple("Explore World", "Browse conferences, programs, and coaches", { vm.push(Route.Explore) }))
            if (lg.phase == Phase.REGULAR) {
                add(Triple("Simulate One Day", "Advance the league by 1 day (S)", { vm.simDay() }))
                add(Triple("Simulate One Week", "Advance the league by 7 days (W)", { vm.simDays(7) }))
            }
            add(Triple("Save Dynasty", "Write save file to disk now (Ctrl+S)", { vm.saveSoon(); vm.toast("Saved") }))
            add(Triple(if (darkNow) "Switch to Light Theme" else "Switch to Dark Theme", "Change appearance (Ctrl+D)", {
                ThemePref.cycle(darkNow)
                vm.toast("Theme: ${ThemePref.mode.label}")
            }))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(P.surface)
                .border(1.dp, P.line, RoundedCornerShape(12.dp))
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("QUICK JUMP", style = T.label, color = P.accent, modifier = Modifier.weight(1f))
                KeyCap("Esc")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(50) },
                singleLine = true,
                placeholder = { Text("Search teams, players, coaches, or actions…", color = P.faint) },
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                    if (q.length < 2) {
                        Text("QUICK ACTIONS", style = T.label.copy(fontSize = 10.sp), color = P.faint, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                        quickActions.forEach { (title, sub, action) ->
                            PaletteRow(title, sub) { onDismiss(); action() }
                        }
                    } else {
                        val matchingActions = quickActions.filter { it.first.contains(q, true) || it.second.contains(q, true) }
                        val matchingTeams = lg.teams.filter {
                            it.school.contains(q, true) || it.name.contains(q, true) || it.abbr.equals(q, true)
                        }.take(8)
                        val matchingPlayers = lg.players.filter {
                            it.name.contains(q, true) || it.short.contains(q, true)
                        }.sortedByDescending { it.ovr }.take(8)
                        val matchingCoaches = lg.coaches.filter { it.name.contains(q, true) }.take(6)

                        if (matchingActions.isEmpty() && matchingTeams.isEmpty() && matchingPlayers.isEmpty() && matchingCoaches.isEmpty()) {
                            Empty("Nothing matches \"$q\".")
                        }

                        if (matchingTeams.isNotEmpty()) {
                            Text(if (lg.pro) "TEAMS" else "SCHOOLS", style = T.label.copy(fontSize = 10.sp), color = P.faint, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                            matchingTeams.forEach { t ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).hoverClick({
                                        onDismiss(); vm.push(Route.TeamPage(t.id))
                                    }).padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TeamBadge(t, 28.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (lg.pro) t.name else t.school, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${t.record} · ${lg.conf(t.confId).abbr}", style = T.small.copy(fontSize = 12.sp), color = P.sub)
                                    }
                                    if (!lg.pro && t.ap in 1..25) Tag("#${t.ap}", P.accent)
                                }
                            }
                        }

                        if (matchingPlayers.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("PLAYERS", style = T.label.copy(fontSize = 10.sp), color = P.faint, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                            matchingPlayers.forEach { p ->
                                val teamName = lg.teams.getOrNull(p.teamId)?.let { if (lg.pro) it.abbr else it.school } ?: "Free Agent"
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).hoverClick({
                                        onDismiss(); vm.sheet = p.id
                                    }).padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${p.pos.name} · $teamName", style = T.small.copy(fontSize = 12.sp), color = P.sub)
                                    }
                                    Text("${shown(p.ovr)}", style = T.numSm, color = tier(shown(p.ovr)))
                                }
                            }
                        }

                        if (matchingCoaches.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("COACHES", style = T.label.copy(fontSize = 10.sp), color = P.faint, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                            matchingCoaches.forEach { c ->
                                val at = lg.teams.getOrNull(c.teamId)?.let { if (lg.pro) it.name else it.school } ?: "Out of coaching"
                                PaletteRow(c.name, "$at · ${c.w}-${c.l}") {
                                    onDismiss(); vm.push(Route.Web(WebNode.COACH, c.id))
                                }
                            }
                        }

                        if (matchingActions.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("ACTIONS", style = T.label.copy(fontSize = 10.sp), color = P.faint, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                            matchingActions.forEach { (title, sub, action) ->
                                PaletteRow(title, sub) { onDismiss(); action() }
                            }
                        }
                    }
                }
                PlatformVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp))
            }
        }
    }
}

@Composable
private fun PaletteRow(title: String, sub: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).hoverClick(onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(title, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Clean modal listing all PC keyboard shortcuts (opened by F1 or the Keys button). */
@Composable
private fun ShortcutsDialog(onDismiss: () -> Unit) {
    val shortcuts = listOf(
        "Ctrl + K" to "Quick Jump (teams, players, coaches, actions)",
        "Space / Enter" to "Play game, next game, or continue",
        "S" to "Simulate one day",
        "W" to "Simulate one week (regular season)",
        "1 – 5" to "Switch main tabs",
        "Esc" to "Go back / close modal",
        "Ctrl + S" to "Save dynasty now",
        "Ctrl + D" to "Toggle Dark / Light theme",
        "Ctrl + ," to "Open Settings & AI",
        "F11" to "Toggle Maximized window",
        "F1" to "Show or hide this list",
    )
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(P.surface)
                .border(1.dp, P.line, RoundedCornerShape(12.dp))
                .padding(20.dp),
        ) {
            Text("PC KEYBOARD SHORTCUTS", style = T.label, color = P.accent)
            Spacer(Modifier.height(4.dp))
            Text("Controls", style = T.h2, color = P.ink)
            Spacer(Modifier.height(14.dp))
            shortcuts.forEachIndexed { idx, (key, desc) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(desc, style = T.body.copy(fontSize = 13.5.sp), color = P.ink, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    KeyCap(key)
                }
                if (idx < shortcuts.lastIndex) Hairline()
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Close", Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
