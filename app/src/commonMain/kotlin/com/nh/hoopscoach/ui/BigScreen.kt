package com.nh.hoopscoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nh.hoopscoach.PlatformVerticalScrollbar
import com.nh.hoopscoach.game.League
import com.nh.hoopscoach.game.OllamaConfig
import com.nh.hoopscoach.game.Phase
import com.nh.hoopscoach.game.Schedule
import com.nh.hoopscoach.game.Season
import com.nh.hoopscoach.game.WebNode

/**
 * The big-screen layout (Windows / PC window, landscape tablet): a three-column command center with
 * navigation, team card, quick search, and AI status on the left, a native desktop broadcast bar
 * and workspace in the middle, and the Live League Desk (headlines, rankings, standings) on the right.
 */
object BigScreen {
    /** From this width the sidebar replaces the bottom bar. */
    val WIDE = 900.dp
    /** From this width the League Desk opens on the right (fits 1080p laptops at 125% and 150% DPI). */
    val WIDEST = 1180.dp
    /** The widest a screen's own content gets. */
    val CONTENT = 1020.dp
    /** The widest a form (new career, loading) gets. */
    val FORM = 640.dp
    val SIDEBAR = 248.dp
    val PANEL = 332.dp

    /** Whether the PC keyboard-shortcuts overlay is open (toggled by F1 or the sidebar button). */
    var showShortcuts by mutableStateOf(false)

    /** Whether the PC Quick Search Command Palette is open (toggled by Ctrl+K or the sidebar search bar). */
    var showCommandPalette by mutableStateOf(false)
}

/** Line icons for the sidebar's extra links and desktop controls, drawn like the tab icons. */
private object SideIcons {
    private fun line(name: String, d: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()

    val Explore = line("explore", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z M15.5 8.5l-2 5-5 2 2-5z")
    val News = line("news", "M5 4.5h11.5v15H6.5A1.5 1.5 0 0 1 5 18z M16.5 8.5H19v9.5a1.5 1.5 0 0 1-3 0 M8 8h5.5 M8 11.5h5.5 M8 15h3.5")
    val Back = line("back", "M14.5 6l-6 6 6 6")
    val Search = line("search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z M20 20l-4.2-4.2")
    val Sun = line("sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M12 2v2 M12 20v2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M2 12h2 M20 12h2 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4")
    val Moon = line("moon", "M20.5 14.5A8.5 8.5 0 0 1 9.5 3.5a8.5 8.5 0 1 0 11 11z")
    val Save = line("save", "M5 4h11l3 3v13H5z M8 4v5h7V4 M8 20v-6h8v6")
    val Keys = line("keys", "M3.5 7.5h17v9h-17z M7 10.5h.5 M10 10.5h.5 M13 10.5h.5 M16 10.5h.5 M8 13.5h8")
}

/** A tab's name as this kind of career calls it. */
@Composable
internal fun tabLabel(vm: GameViewModel, t: Tab): String =
    if (t == Tab.RECRUIT && vm.league?.let { com.nh.hoopscoach.game.NbaCoach.active(it) } == true) "Trades"
    else if (t == Tab.RECRUIT && vm.league?.playerMode == true) "Me" else t.label

@Composable
internal fun BigScreenShell(vm: GameViewModel, lg: League, wide: Boolean) {
    Row(Modifier.fillMaxSize().background(P.bg)) {
        Sidebar(vm, lg)
        // Subtle 1dp vertical divider between sidebar and main workspace.
        Box(Modifier.width(1.dp).fillMaxHeight().background(P.line))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            // Docked desktop top command bar: flat native broadcast strip anchored cleanly at the top.
            val flowOnScreen = vm.tab == Tab.TODAY && (lg.phase == Phase.WRAP_UP || lg.phase == Phase.OFFSEASON)
            if (vm.stack.isEmpty() && !flowOnScreen) {
                Box(
                    Modifier.fillMaxWidth().background(P.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.widthIn(max = BigScreen.CONTENT).fillMaxWidth()) {
                        if (lg.pro) {
                            Box(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) { ProContinueBar(vm, lg) }
                        } else {
                            DesktopContinueBar(vm, lg)
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = BigScreen.CONTENT).fillMaxSize()) {
                    Screens(vm, lg, Modifier.fillMaxSize())
                }
            }
        }
        if (wide) {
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
 * Native flat desktop broadcast command bar: shows today's opponent badge, matchup pills,
 * quick Sim Day / Sim Week buttons, primary Play/Continue action, and the More sim menu.
 */
@Composable
private fun DesktopContinueBar(vm: GameViewModel, lg: League) {
    val u = lg.user
    val game = Season.userGameToday(lg)
    var menu by remember { mutableStateOf(false) }
    val offseason = lg.phase == Phase.WRAP_UP || lg.phase == Phase.OFFSEASON
    SideEffect {
        val offDay = game == null && lg.phase == Phase.REGULAR && lg.games.any { !it.played && it.involves(lg.userTeamId) && it.day <= Schedule.REG_DAYS }
        vm.keyPrimary = when {
            offseason -> { -> vm.select(Tab.TODAY) }
            game != null -> { -> vm.startLive() }
            offDay -> { -> vm.simToNextGame() }
            else -> { -> vm.simDay() }
        }
        vm.keySim = if (offseason) null else { -> vm.simDay() }
    }
    DisposableEffect(Unit) { onDispose { vm.keyPrimary = null; vm.keySim = null } }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (lg.phase) {
            Phase.WRAP_UP, Phase.OFFSEASON -> {
                val draft = com.nh.hoopscoach.game.Road.inGreenRoom(lg)
                val done = lg.road?.ended == true && !draft
                Column(Modifier.weight(1f)) {
                    Text(
                        if (draft) "DRAFT NIGHT" else if (done) "CAREER COMPLETE" else if (lg.phase == Phase.WRAP_UP) "SEASON COMPLETE" else "OFFSEASON",
                        style = T.label,
                        color = P.accent,
                    )
                    Text(
                        if (draft) "Back to the green room" else if (done) "See how it ended" else if (lg.phase == Phase.WRAP_UP) "Review the ${lg.season} season" else "Pick up where you left off",
                        style = T.head.copy(fontSize = 15.5.sp),
                        color = P.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SmallButton("Continue  ·  Space", primary = true) { vm.select(Tab.TODAY) }
            }
            else -> {
                if (game != null) {
                    val opp = lg.team(game.opp(u.id))
                    val where = when { game.neutral -> "NEUTRAL"; game.home == u.id -> "HOME"; else -> "AWAY" }
                    val tag = if (game.day <= Schedule.REG_DAYS) "GAME ${u.gp + 1}" else game.label.substringAfter("· ").uppercase()
                    val rival = lg.rivalry(game) != null
                    Box(Modifier.hoverClick({ vm.push(Route.TeamPage(opp.id)) }).clip(CircleShape)) {
                        TeamBadge(opp, 36.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tag, style = T.label.copy(fontSize = 10.5.sp), color = P.accent, maxLines = 1)
                            Tag(where, if (game.home == u.id) P.good else P.sub)
                            if (rival) Tag("RIVALRY", P.bad)
                        }
                        Text(
                            "${if (game.home == u.id || game.neutral) "vs" else "at"} ${teamLabel(opp)} (${opp.record})",
                            style = T.head.copy(fontSize = 15.5.sp),
                            color = P.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        Text(Season.statusLine(lg).uppercase(), style = T.label.copy(fontSize = 10.5.sp), color = P.accent, maxLines = 1)
                        Text(
                            if (lg.phase == Phase.REGULAR) "Off day — ready to advance" else "Your team is off today",
                            style = T.head.copy(fontSize = 15.5.sp),
                            color = P.ink,
                            maxLines = 1,
                        )
                    }
                }

                // Desktop action cluster: More menu + Sim Week + Sim Day + Primary CTA
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (menu) P.accentSoft else P.surface2)
                                .border(1.dp, P.line, RoundedCornerShape(10.dp))
                                .hoverClick({ menu = true }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.MoreVert, "More sim options", tint = if (menu) P.accent else P.sub, modifier = Modifier.size(18.dp))
                        }
                        AppMenu(menu, { menu = false }, title = "Sim ahead") {
                            fun pick(a: () -> Unit) { menu = false; a() }
                            val left = lg.games.count { it.involves(u.id) && !it.played && it.day <= Schedule.REG_DAYS }
                            if (lg.phase == Phase.REGULAR) {
                                AppMenuItem("Sim one week", "The next 7 days (W)", MenuIcons.Week) { pick { vm.simDays(7) } }
                                AppMenuItem("Sim to the conference tournament", "$left regular-season ${if (left == 1) "game" else "games"} left", MenuIcons.Calendar) {
                                    pick { vm.simToPhase(Phase.CONF_TOURNEY, "Simulating the regular season", Schedule.REG_DAYS - lg.day + 1) }
                                }
                            }
                            if (lg.phase != Phase.NCAA) AppMenuItem("Sim to Selection Sunday", "Conference tournaments, then the bracket", MenuIcons.Bracket) {
                                pick { vm.simToPhase(Phase.NCAA, "Simulating to Selection Sunday") }
                            }
                            AppMenuDivider()
                            AppMenuItem("Sim to the end of the season", "Through the national championship", MenuIcons.Trophy) {
                                pick { vm.simToPhase(Phase.WRAP_UP, "Simulating the rest of the season") }
                            }
                            AppMenuDivider()
                            AppMenuItem("Help & glossary", "How to play, and what every term means", MenuIcons.Help) { pick { vm.push(Route.Help("")) } }
                        }
                    }

                    if (lg.phase == Phase.REGULAR) {
                        SmallButton("Week · W") { vm.simDays(7) }
                    }

                    if (game != null) {
                        SmallButton("Sim · S") { vm.simDay() }
                        SmallButton("Play · Space", primary = true) { vm.startLive() }
                    } else if (lg.phase == Phase.REGULAR && lg.games.any { !it.played && it.involves(u.id) && it.day <= Schedule.REG_DAYS }) {
                        SmallButton("Day · S") { vm.simDay() }
                        SmallButton("Next game · Space", primary = true) { vm.simToNextGame() }
                    } else {
                        SmallButton((if (lg.phase == Phase.REGULAR) "Next day" else "Sim round") + " · Space", primary = true) { vm.simDay() }
                    }
                }
            }
        }
    }
}

/** A sidebar navigation row with a left accent indicator pill, hover feedback, and keyboard shortcut cap. */
@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    key: String? = null,
    color: Color = P.sub,
    onClick: () -> Unit,
) {
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 2.dp).fillMaxWidth().clip(RoundedCornerShape(11.dp))
            .background(if (selected) P.accentSoft else Color.Transparent)
            .hoverClick(onClick).padding(start = 8.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(3.dp).height(18.dp).clip(RoundedCornerShape(2.dp))
                .background(if (selected) P.accent else Color.Transparent),
        )
        Spacer(Modifier.width(9.dp))
        Icon(icon, null, tint = if (selected) P.accent else color, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(11.dp))
        Text(
            label,
            style = T.bodyB.copy(fontSize = 14.sp),
            color = if (selected) P.ink else color,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (key != null) KeyCap(key)
    }
}

/** A compact keyboard keycap badge. */
@Composable
private fun KeyCap(key: String) {
    Box(
        Modifier.clip(RoundedCornerShape(5.dp))
            .background(P.bg.copy(alpha = 0.7f))
            .border(1.dp, P.line, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(key, style = T.small.copy(fontSize = 10.sp), color = P.faint, maxLines = 1)
    }
}

@Composable
private fun SideHeading(text: String) =
    Text(
        text.uppercase(),
        style = T.label.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
        color = P.faint,
        modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 5.dp),
    )

/** Summarize whether AI is ready, needs setup, or is turned off, for the sidebar quick-status card. */
private fun aiStatusSummary(cfg: OllamaConfig): Triple<String, String, Int> {
    if (!cfg.enabled) return Triple("AI Writer · Off", "Set up Gemini, Ollama & more", 0)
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
        Triple("AI · ${cfg.providerDisplayName}", "Add key or configure", 1)
    }
}

@Composable
private fun Sidebar(vm: GameViewModel, lg: League) {
    val u = lg.user
    val pc = com.nh.hoopscoach.SaveTransfer.host != null
    val scroll = rememberScrollState()
    val teamTint = P.accent

    Column(Modifier.width(BigScreen.SIDEBAR).fillMaxHeight().background(P.surface)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 16.dp, bottom = 12.dp)) {
                // Brand bar
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(26.dp).clip(RoundedCornerShape(7.dp))
                            .background(Brush.linearGradient(listOf(P.accent, mix(P.accent, P.hero, 0.5f)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("H", style = T.h2.copy(fontSize = 15.sp), color = P.onAccent)
                    }
                    Spacer(Modifier.width(9.dp))
                    Text("HOOPS DYNASTY", style = T.label.copy(fontSize = 11.5.sp, letterSpacing = 1.2.sp), color = P.ink, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.clip(RoundedCornerShape(5.dp)).background(P.accentSoft).padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text("PRO", style = T.label.copy(fontSize = 9.5.sp, letterSpacing = 0.8.sp), color = P.accent)
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Quick Jump Search Trigger (Ctrl+K)
                if (pc) {
                    Row(
                        Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(P.surface2)
                            .border(1.dp, P.line, RoundedCornerShape(10.dp))
                            .hoverClick({ BigScreen.showCommandPalette = true })
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(SideIcons.Search, "Quick search", tint = P.faint, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Quick jump…", style = T.small.copy(fontSize = 12.5.sp), color = P.faint, modifier = Modifier.weight(1f), maxLines = 1)
                        KeyCap("Ctrl+K")
                    }
                    Spacer(Modifier.height(10.dp))
                }

                // Team identity card with subtle team accent bar
                Column(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(P.surface2)
                        .border(1.dp, P.line, RoundedCornerShape(14.dp))
                        .hoverClick({ vm.push(Route.TeamPage(u.id)) }),
                ) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(teamTint))
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TeamBadge(u, 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (lg.pro) u.name else u.school,
                                    style = T.head.copy(fontSize = 15.5.sp),
                                    color = P.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    Season.statusLine(lg),
                                    style = T.small.copy(fontSize = 12.sp),
                                    color = P.sub,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(P.surface.copy(alpha = 0.85f)).padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MiniStat("Record", "${u.w}-${u.l}", Modifier.weight(1f))
                            if (!lg.pro) MiniStat("Conf", u.confRecord, Modifier.weight(1f))
                            MiniStat(
                                if (lg.pro) "Season" else "Rank",
                                if (lg.pro) "${lg.season}" else if (u.ap in 1..25) "#${u.ap}" else "NR",
                                Modifier.weight(1f),
                                color = if (!lg.pro && u.ap in 1..25) P.accent else P.ink,
                            )
                        }
                    }
                }

                SideHeading("Play")
                Tab.entries.forEachIndexed { i, t ->
                    val on = vm.tab == t && vm.stack.isEmpty()
                    NavItem(
                        GameIcons.tab(tabIconKind(vm, t), on),
                        tabLabel(vm, t),
                        selected = on,
                        key = if (pc) "${i + 1}" else null,
                    ) { vm.stack.clear(); vm.select(t) }
                }

                SideHeading("Desk")
                if (!lg.pro) NavItem(MenuIcons.Calendar, "Calendar", selected = vm.stack.lastOrNull() == Route.Calendar) { vm.push(Route.Calendar) }
                NavItem(SideIcons.News, "News", selected = vm.stack.lastOrNull() == Route.News) { vm.push(Route.News) }
                NavItem(SideIcons.Explore, "Explore", selected = vm.stack.lastOrNull() == Route.Explore) { vm.push(Route.Explore) }
                NavItem(
                    NavIcons.Gear,
                    "Settings & AI",
                    selected = vm.stack.lastOrNull() == Route.Settings,
                    key = if (pc) "Ctrl+," else null,
                ) { vm.push(Route.Settings) }

                // Compact AI Writer status card so PC users can see & open AI settings in one click.
                Spacer(Modifier.height(10.dp))
                val (aiTitle, aiSub, aiState) = aiStatusSummary(lg.ollama)
                val dotColor = when (aiState) {
                    2 -> P.good
                    1 -> P.warn
                    else -> P.faint
                }
                Row(
                    Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(P.surface2)
                        .border(1.dp, if (aiState == 2) P.good.copy(alpha = 0.35f) else P.line, RoundedCornerShape(11.dp))
                        .hoverClick({ vm.push(Route.Settings) })
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(aiTitle, style = T.bodyB.copy(fontSize = 12.5.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(aiSub, style = T.small.copy(fontSize = 11.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
                if (vm.stack.isNotEmpty()) {
                    NavItem(SideIcons.Back, "Back", key = if (pc) "Esc" else null, color = P.accent) { vm.back() }
                }
            }
            PlatformVerticalScrollbar(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 6.dp, bottom = 6.dp))
        }

        // Desktop footer utility bar: Theme toggle, Quick Save, Keyboard Shortcuts.
        if (pc) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val darkNow = P.dark
                SidebarToolButton(
                    icon = if (darkNow) SideIcons.Sun else SideIcons.Moon,
                    label = if (darkNow) "Light" else "Dark",
                    modifier = Modifier.weight(1f),
                ) {
                    ThemePref.cycle(darkNow)
                    vm.toast("Theme: ${ThemePref.mode.label}")
                }
                SidebarToolButton(
                    icon = SideIcons.Save,
                    label = "Save",
                    modifier = Modifier.weight(1f),
                ) {
                    vm.saveSoon()
                    vm.toast("Saved")
                }
                SidebarToolButton(
                    icon = SideIcons.Keys,
                    label = "Keys",
                    modifier = Modifier.weight(1f),
                ) {
                    BigScreen.showShortcuts = true
                }
            }
        }
    }
}

@Composable
private fun SidebarToolButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(P.surface2)
            .border(1.dp, P.line, RoundedCornerShape(8.dp))
            .hoverClick(onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = P.sub, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = T.small.copy(fontSize = 11.5.sp), color = P.sub, maxLines = 1)
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier, color: Color = P.ink) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = T.numSm.copy(fontSize = 17.sp), color = color, maxLines = 1)
        Text(label.uppercase(), style = T.label.copy(fontSize = 9.sp), color = P.faint, maxLines = 1)
    }
}

/**
 * The Live League Desk on the right side of the PC window: today's headlines, the rankings, and
 * the user's conference standings, framed in its own clean surface with a native scrollbar.
 */
@Composable
private fun LeaguePanel(vm: GameViewModel, lg: League) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    Column(Modifier.width(BigScreen.PANEL).fillMaxHeight().background(P.surface)) {
        // Desk header
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("LEAGUE DESK", style = T.label.copy(fontSize = 11.sp, letterSpacing = 1.2.sp), color = P.sub, modifier = Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(6.dp)).background(P.surface2).border(1.dp, P.line, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text("Season ${lg.season}", style = T.small.copy(fontSize = 11.sp), color = P.sub)
            }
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
                        Section(if (lg.pro) "Best records" else "AP Top 25", action = "League", onAction = { vm.stack.clear(); vm.select(Tab.LEAGUE) })
                        if (ranked.isEmpty()) Empty("Rankings come out once games are played.")
                        else GroupList(ranked) { t -> TeamLine(vm, lg, if (lg.pro) "${ranked.indexOf(t) + 1}" else "${t.ap}", t, "${t.w}-${t.l}") }
                    }
                    else -> {
                        val u = lg.user
                        val table = if (lg.pro) com.nh.hoopscoach.game.ProSeason.standings(lg, u.confId) else Season.standings(lg, u.confId)
                        val confName = runCatching { if (lg.pro) "Conference" else lg.conf(u.confId).name }.getOrDefault("Conference")
                        Section(confName, action = "League", onAction = { vm.stack.clear(); vm.select(Tab.LEAGUE) })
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
    ListRow(onClick = { vm.push(Route.TeamPage(t.id)) }, modifier = if (me) Modifier.background(P.accentSoft.copy(alpha = 0.55f)) else Modifier) {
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
    val quickActions = remember(lg.pro, lg.phase, darkNow) {
        buildList {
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
            Modifier.widthIn(max = 540.dp).fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(P.surface)
                .border(1.dp, P.line, RoundedCornerShape(20.dp))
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
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverClick({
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
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverClick({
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).hoverClick(onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(title, style = T.bodyB.copy(fontSize = 14.sp), color = P.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, style = T.small.copy(fontSize = 12.sp), color = P.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Clean modal listing all PC keyboard shortcuts (opened by F1 or the sidebar Keys button). */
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
                .clip(RoundedCornerShape(20.dp))
                .background(P.surface)
                .border(1.dp, P.line, RoundedCornerShape(20.dp))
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
