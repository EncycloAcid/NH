package com.nh.hoopscoach.game

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How hot a team rivalry runs. Every meeting adds to it (more for a close one, overtime, a playoff game,
 * a blowout or the series changing hands); each season apart cools it. Both leagues.
 */
object RivalryHeat {
    const val MAX = 20

    /** NBA teams meet three or four times a season, so a season apart cools them more. */
    private fun cool(lg: League) = if (lg.pro) 5 else 3

    /** The heat today, cooled for the seasons since it was last stoked. */
    fun of(lg: League, r: Rivalry): Int =
        if (r.heatSeason <= 0) r.heat else (r.heat - cool(lg) * (lg.season - r.heatSeason).coerceAtLeast(0)).coerceAtLeast(0)

    fun label(h: Int) = when { h >= 12 -> "Bitter"; h >= 7 -> "Heated"; h >= 3 -> "Warm"; else -> "Cold" }

    fun label(lg: League, r: Rivalry) = label(of(lg, r))

    private fun postseason(g: Game) = g.type == GameType.PLAYOFF || g.type == GameType.NCAA || g.type == GameType.CONF_TOURNEY || g.type == GameType.NIT

    /** After a meeting, before the streak is updated: the heat and the meetings log. */
    fun record(lg: League, r: Rivalry, g: Game) {
        if (r.meetings.any { it.gameId == g.id && it.season == lg.season }) return
        val w = g.winner()
        val margin = abs(g.hs - g.aws)
        // College rivals meet once or twice a year, so every meeting counts; NBA meetings count when they're close or matter.
        var add = if (lg.pro) 0 else 1
        if (margin <= 3) add += 2 else if (margin <= 6) add += 1
        if (g.ot > 0) add += 2
        if (postseason(g)) add += if (lg.pro) 2 else 3
        if (margin >= 20) add += 1
        if (r.lastWinner >= 0 && r.lastWinner != w) add += 1
        r.heat = (of(lg, r) + add).coerceAtMost(MAX)
        r.heatSeason = lg.season
        r.meetings += RivalryMeeting(lg.season, g.day, g.id, w, g.loser(), maxOf(g.hs, g.aws), minOf(g.hs, g.aws), g.ot, postseason(g), g.label)
        while (r.meetings.size > 20) r.meetings.removeAt(0)
    }

    /** Biggest wins in the log for [teamId], widest margin first. */
    fun biggestWins(r: Rivalry, teamId: Int, n: Int = 3) = r.meetings.filter { it.winner == teamId }.sortedByDescending { it.ws - it.ls }.take(n)
}

/**
 * The NBA's rivalries, made real: the classic pairs are named rivalries with a series record, the home-crowd
 * edge, the pregame mindset ([RivalryPsyche]), heat and a meetings log, just like college. Playoff series
 * between rivals get billed as such, and a long, close series forges a new one. Rivalry Week is the week
 * around Rivalry Night.
 */
object NbaRivalries {
    /** A pair by abbreviation, with the older abbreviations of the same franchises for past eras. */
    private class Def(val a: List<String>, val b: List<String>, val name: String = "")

    private val LIST = listOf(
        Def(listOf("BOS"), listOf("LAL")),
        Def(listOf("NYK"), listOf("BKN", "NJN"), "Battle of New York"),
        Def(listOf("CHI"), listOf("DET")),
        Def(listOf("BOS"), listOf("PHI")),
        Def(listOf("LAL"), listOf("LAC"), "Battle of L.A."),
        Def(listOf("NYK"), listOf("MIA")),
        Def(listOf("NYK"), listOf("IND")),
        Def(listOf("BOS"), listOf("MIA")),
        Def(listOf("GSW"), listOf("CLE")),
        Def(listOf("SAS"), listOf("DAL"), "I-35 Rivalry"),
        Def(listOf("SAS"), listOf("HOU"), "I-10 Rivalry"),
        Def(listOf("LAL"), listOf("SAS")),
        Def(listOf("PHX"), listOf("SAS")),
        Def(listOf("LAL"), listOf("DET")),
        Def(listOf("LAL"), listOf("PHX")),
        Def(listOf("CHI"), listOf("CLE")),
        Def(listOf("MIA"), listOf("ORL"), "Sunshine State Rivalry"),
        Def(listOf("DEN"), listOf("UTA"), "Rocky Mountain Rivalry"),
        Def(listOf("POR"), listOf("SEA"), "I-5 Rivalry"),
        Def(listOf("GSW"), listOf("HOU")),
        Def(listOf("MEM", "VAN"), listOf("NOP", "NOH", "NOK"), "Southwest Showdown"),
        Def(listOf("MIL"), listOf("CHI")),
        Def(listOf("BOS"), listOf("DET")),
    )

    fun short(lg: League, t: Team) = if (lg.pro) t.mascot.ifEmpty { t.name } else t.school

    /** The named NBA rivalries for this league's teams. Safe to call any time; adds only what's missing. */
    fun ensure(lg: League) {
        if (!lg.pro || lg.teams.isEmpty()) return
        val byAbbr = lg.teams.associateBy { it.abbr }
        for (d in LIST) {
            val x = d.a.firstNotNullOfOrNull { byAbbr[it] } ?: continue
            val y = d.b.firstNotNullOfOrNull { byAbbr[it] } ?: continue
            if (x.id == y.id || lg.rivalry(x.id, y.id) != null) continue
            lg.rivals += Rivalry(x.id, y.id, d.name.ifEmpty { "${short(lg, x)}–${short(lg, y)}" })
        }
    }

    /** The heading for a rivalry: its name, or the two teams. */
    fun title(lg: League, r: Rivalry): String =
        if (r.name.isNotEmpty() && r.name != "Emerging rivalry") r.name
        else "${short(lg, lg.team(r.a))}–${short(lg, lg.team(r.b))}"

    /** Rivalry Week: rivalry games in the week around Rivalry Night. */
    fun isRivalryWeek(lg: League, g: Game): Boolean {
        val day = lg.proState?.rivalryDay ?: 0
        return lg.pro && day > 0 && abs(g.day - day) <= 3 && lg.rivalry(g) != null
    }

    /** The games of a playoff series so far: wins for [Series.hi] and [Series.lo] counted from the box scores. */
    private fun tally(lg: League, s: Series): Pair<Int, Int> {
        var hi = 0; var lo = 0
        for (id in s.gameIds) { val g = lg.game(id); if (!g.played) continue; if (g.winner() == s.hi) hi++ else lo++ }
        return hi to lo
    }

    fun seriesOf(lg: League, g: Game): Series? = if (g.type != GameType.PLAYOFF) null else lg.proState?.series?.firstOrNull { g.id in it.gameIds }

    /** A pro game is over: the series record, the mindset, the heat, and the headline. */
    fun afterGame(lg: League, g: Game) {
        if (!lg.pro || !g.played) return
        val s = seriesOf(lg, g)
        val r = lg.rivalry(g)
        if (r != null) {
            val w = lg.team(g.winner()); val l = lg.team(g.loser())
            if (w.id == r.a) r.aWins++ else r.bWins++
            RivalryHeat.record(lg, r, g)
            RivalryPsyche.afterGame(r, g)
            val mine = g.involves(lg.userTeamId)
            if (mine || s != null || RivalryHeat.of(lg, r) >= 12) {
                val margin = abs(g.hs - g.aws)
                val head = when {
                    g.ot > 0 -> "the ${w.name} outlast the ${l.name} in overtime"
                    margin >= 20 -> "the ${w.name} rout the ${l.name}"
                    margin <= 3 -> "the ${w.name} edge the ${l.name}"
                    else -> "the ${w.name} beat the ${l.name}, ${maxOf(g.hs, g.aws)}-${minOf(g.hs, g.aws)}"
                }
                lg.news += News(lg.season, lg.day, "${title(lg, r)}: ${head.replaceFirstChar { it.uppercase() }}", mine, g.id, "rivalry",
                    "The all-time series stands at ${r.winsFor(w.id)}-${r.winsFor(l.id)} for the ${w.mascot}" +
                        (if (r.streak >= 3) ", winners of ${r.streak} straight" else "") + ". The rivalry runs ${RivalryHeat.label(lg, r).lowercase()}.",
                    "Hoops Wire Rivalries", w.id)
            }
        }
        if (s != null) seriesEnd(lg, s)
    }

    /** A series that's just ended: a long, close one forges a rivalry. */
    private fun seriesEnd(lg: League, s: Series) {
        if (s.bestOf < 7) return
        val (hi, lo) = tally(lg, s)
        if (maxOf(hi, lo) < 4) return
        if (lg.rivalry(s.hi, s.lo) != null) return
        val games = s.gameIds.map { lg.game(it) }.filter { it.played }
        val close = games.count { abs(it.hs - it.aws) <= 5 || it.ot > 0 }
        if (!(games.size == 7 && close >= 3) && !(games.size == 6 && close >= 4)) return
        val a = lg.team(s.hi); val b = lg.team(s.lo)
        val r = Rivalry(minOf(a.id, b.id), maxOf(a.id, b.id), "Emerging rivalry", aWins = 0, bWins = 0)
        for (g in games) { if (g.winner() == r.a) r.aWins++ else r.bWins++; RivalryHeat.record(lg, r, g); RivalryPsyche.afterGame(r, g) }
        lg.rivals += r
        val w = lg.team(if (hi > lo) s.hi else s.lo)
        lg.news += News(lg.season, lg.day, "A new rivalry: the ${a.mascot} and the ${b.mascot}, forged in ${games.size} games",
            s.involves(lg.userTeamId), -1, "rivalry",
            "$close of the ${games.size} games were one-possession finishes or went to overtime. The ${w.name} won the series; nobody in either building will forget it.",
            "Hoops Wire Rivalries", w.id)
    }

    /** Game 1 of a playoff series is set: rivals get billed as a rivalry series. */
    fun seriesStart(lg: League, s: Series) {
        if (s.bestOf == 1) return
        val r = lg.rivalry(s.hi, s.lo) ?: return
        val a = lg.team(s.hi); val b = lg.team(s.lo)
        val lead = if (r.winsFor(a.id) >= r.winsFor(b.id)) a else b
        val trail = if (lead == a) b else a
        lg.news += News(lg.season, lg.day, "Rivalry series: the ${b.name} and the ${a.name} meet in the ${ProSeason.roundName(s)}",
            s.involves(lg.userTeamId), -1, "rivalry",
            "${title(lg, r)} goes to the playoffs. The ${lead.mascot} lead the all-time series ${r.winsFor(lead.id)}-${r.winsFor(trail.id)}, and it runs ${RivalryHeat.label(lg, r).lowercase()}.",
            "Hoops Wire Rivalries", a.id)
    }

    /** Is this playoff series between rivals? */
    fun isRivalrySeries(lg: League, s: Series) = s.bestOf > 1 && lg.rivalry(s.hi, s.lo) != null
}

/**
 * The player's rival as a whole career storyline: trash talk before every duel and how you answer it,
 * the mindset it puts both of you in, the heat between you, playoff series against him, his combine beside
 * yours, the legacy edge, and when one of you retires, the verdict: who won the rivalry?
 */
object RivalStory {
    /** One side of the comparison. */
    class Side(
        val pid: Int, val name: String, val last: String, val team: String, val pick: Int,
        val seasons: Int, val gp: Int, val pts: Int, val ppg: Double, val rpg: Double, val apg: Double,
        val rings: Int, val mvps: Int, val finalsMvps: Int, val allStars: Int, val duelWins: Int, val seriesWins: Int,
    )

    fun on(lg: League) = lg.road?.let { it.rivalId >= 0 } == true

    private fun cool(lg: League) {
        val r = lg.road ?: return
        if (r.rivalHeatSeason in 1 until lg.season) {
            r.rivalHeat = (r.rivalHeat - 3 * (lg.season - r.rivalHeatSeason)).coerceAtLeast(0)
            r.rivalHeatSeason = lg.season
        }
    }

    fun heat(lg: League): Int { cool(lg); return lg.road?.rivalHeat ?: 0 }

    private fun stoke(lg: League, n: Int) {
        val r = lg.road ?: return
        cool(lg)
        r.rivalHeat = (r.rivalHeat + n).coerceIn(0, RivalryHeat.MAX)
        r.rivalHeatSeason = lg.season
    }

    private fun handle(p: Player) = p.name.replace(" ", "").replace(".", "").replace("'", "").lowercase()

    // ---------- trash talk ----------

    /** Each day: if a duel is tonight or tomorrow and he hasn't said anything about it yet, he might. */
    fun daily(lg: League) {
        val r = lg.road ?: return
        if (r.ended || r.rivalId < 0) return
        val g = Rival.nextDuel(lg) ?: return
        if (g.day > lg.day + 1 || r.rivalTalkGame == g.id) return
        val rv = Rival.active(lg) ?: return
        val h = lg.hero ?: return
        val roll = kotlin.random.Random(g.id * 7919L + lg.season).nextDouble()
        val playoff = g.type == GameType.PLAYOFF || g.type == GameType.NCAA
        if (roll > 0.45 + heat(lg) * 0.05 + (if (playoff) 0.4 else 0.0)) return
        val (w, l) = Rival.record(lg)
        val last = r.duels.lastOrNull()
        val pool = mutableListOf(
            "Circle the date. I already did. @${handle(h)}",
            "Same class, same position, different levels. Tomorrow you'll see.",
            "Everybody keeps asking me about ${h.last}. Ask me again after tomorrow.",
            "I don't do rivalries. Rivalries are for guys who win sometimes.",
        )
        if (w > l) pool += "${h.last} is up ${w}-${l} on me and the whole world acts like it's over. Tomorrow."
        if (l > w) pool += "${l}-${w}. Somebody tell ${h.last} that's the score. 🤷"
        if (last != null && !last.won) pool += "Last time: ${last.him} on his head. Running it back."
        if (last != null && last.won) pool += "He got one. I've been in the gym every day since."
        if (playoff) pool += "Seven games is a long time to guard me, ${h.last}."
        val jab = pool[(roll * 1000).toInt() % pool.size].let { if (g.day <= lg.day) it.replace("Tomorrow", "Tonight").replace("tomorrow", "tonight") else it }
        r.rivalTalkGame = g.id
        r.rivalTalk = jab
        r.rivalTalkPick = -1
        r.rivalMind = 0
        r.rivalHisMind = 1
        Media.post(lg, rv.name, handle(rv), "rival", jab, Media.likes(lg, 0.02), verified = true, gameId = g.id)
        val lead = when {
            w + l == 0 -> "It'll be their first meeting."
            l > w -> "${rv.last} leads the head-to-head $l-$w."
            else -> "${h.last} leads the head-to-head $w-$l."
        }
        lg.news += News(lg.season, lg.day, "${rv.name} fires a shot at ${h.name} before the ${if (r.duels.isEmpty()) "showdown" else "rematch"}", true, g.id, "rival",
            "On the eve of the ${if (r.duels.isEmpty()) "first" else "next"} meeting, ${rv.name} took to social media: \"$jab\" $lead Everybody's waiting on ${h.last}'s answer.",
            "Hoops Wire", rv.teamId, rv.id)
    }

    /** The trash talk waiting on an answer, if any: the game and what he said. */
    fun pending(lg: League): Pair<Game, String>? {
        val r = lg.road ?: return null
        if (r.rivalTalkGame < 0 || r.rivalTalkPick >= 0) return null
        val g = lg.games.firstOrNull { it.id == r.rivalTalkGame && !it.played } ?: return null
        return g to r.rivalTalk
    }

    val ANSWERS = listOf("Fire back", "Stay humble", "Ignore it")
    val ANSWER_EFFECTS = listOf(
        "Followers up, brash persona, both of you locked in. The rivalry heats up.",
        "Humble persona, a quiet focus for you. Nothing for him to pin up.",
        "No reply. He's still locked in; the rivalry cools a little.",
    )

    /** How you answer: 0 fire back, 1 stay humble, 2 ignore it. */
    fun answer(lg: League, pick: Int) {
        val r = lg.road ?: return
        val (g, _) = pending(lg) ?: return
        val h = lg.hero ?: return
        val rv = Rival.player(lg) ?: return
        r.rivalTalkPick = pick.coerceIn(0, 2)
        when (r.rivalTalkPick) {
            0 -> {
                r.persona = (r.persona + 1).coerceAtMost(10)
                r.followers += maxOf(2_000, (r.followers * 0.03).roundToInt())
                r.rivalMind = 2; r.rivalHisMind = 2
                stoke(lg, 2)
                val reply = Rng.pick(listOf(
                    "@${handle(rv)} talk is cheap. See you at tip.",
                    "Keep my name out your mouth and in your scouting report. @${handle(rv)}",
                    "Funny. I don't remember you being this loud when I had 30 on you. @${handle(rv)}",
                ))
                Media.post(lg, h.name, handle(h), "self", reply, Media.likes(lg, 0.03), verified = true, gameId = g.id)
                lg.news += News(lg.season, lg.day, "${h.last} fires back at ${rv.last}: \"${reply.replace(Regex("\\s*@\\w+\\s*"), " ").trim()}\"", true, g.id, "rival",
                    "The war of words is on. ${h.name} answered ${rv.name} in kind; both of them will be wired for this one.", "Hoops Wire", h.teamId, h.id)
            }
            1 -> {
                r.persona = (r.persona - 1).coerceAtLeast(-10)
                r.rivalMind = 1; r.rivalHisMind = 1
                Media.post(lg, h.name, handle(h), "self", "Respect to ${rv.last}. He makes me better. We'll handle it on the court.", Media.likes(lg, 0.015), verified = true, gameId = g.id)
            }
            else -> {
                r.rivalMind = 0; r.rivalHisMind = 1
                stoke(lg, -1)
            }
        }
    }

    /** The make bonus each of you carries into [g] from the exchange (player id to bonus). */
    fun minds(lg: League, g: Game): Map<Int, Double> {
        val r = lg.road ?: return emptyMap()
        if (r.rivalTalkGame != g.id || r.rivalId < 0) return emptyMap()
        return mapOf(lg.heroId to r.rivalMind * RivalryPsyche.MAKE * 1.5, r.rivalId to r.rivalHisMind * RivalryPsyche.MAKE * 1.5)
    }

    // ---------- after a duel and a series ----------

    /** After a duel: the heat. */
    fun afterDuel(lg: League, g: Game, d: Duel) {
        var add = 1
        if (abs(d.me - d.him) <= 3) add++
        if (g.type == GameType.PLAYOFF || g.type == GameType.NCAA) add += 2
        if (d.me >= 40 || d.him >= 40) add++
        if (lg.road?.rivalTalkGame == g.id && lg.road?.rivalTalkPick == 0) add++
        stoke(lg, add)
    }

    /** A pro playoff game: if it finished a series between your team and his, count it. */
    fun afterPlayoffGame(lg: League, g: Game) {
        val r = lg.road ?: return
        if (r.rivalId < 0 || g.type != GameType.PLAYOFF) return
        val h = lg.hero ?: return
        val rv = Rival.active(lg) ?: return
        val s = NbaRivalries.seriesOf(lg, g) ?: return
        if (!s.involves(h.teamId) || !s.involves(rv.teamId) || s.bestOf == 1) return
        val need = s.bestOf / 2 + 1
        var mine = 0; var his = 0
        for (id in s.gameIds) { val x = lg.game(id); if (!x.played) continue; if (x.winner() == h.teamId) mine++ else his++ }
        if (maxOf(mine, his) < need) return
        val key = lg.season * 100 + s.round * 10 + s.slot
        if (key in r.rivalSeriesKeys) return
        r.rivalSeriesKeys += key
        val won = mine > his
        if (won) r.rivalSeriesW++ else r.rivalSeriesL++
        stoke(lg, 4)
        val round = ProSeason.roundName(s)
        lg.news += News(lg.season, lg.day,
            if (won) "${h.last} ends ${rv.last}'s season: ${lg.team(h.teamId).mascot} win the ${round.lowercase()} series $mine-$his"
            else "${rv.last} ends ${h.last}'s season: ${lg.team(rv.teamId).mascot} win the ${round.lowercase()} series $his-$mine",
            true, g.id, "rival",
            "The rivalry went to the playoffs and ${if (won) h.name else rv.name} came out of it. " +
                "Playoff series between them: ${h.last} ${r.rivalSeriesW}, ${rv.last} ${r.rivalSeriesL}.", "Hoops Wire", if (won) h.teamId else rv.teamId)
    }

    /** Game 1 of a series against his team: the billing. */
    fun seriesStart(lg: League, s: Series) {
        val h = lg.hero ?: return
        val rv = Rival.active(lg) ?: return
        if (s.bestOf == 1 || !s.involves(h.teamId) || !s.involves(rv.teamId) || h.teamId == rv.teamId) return
        stoke(lg, 2)
        val (w, l) = Rival.record(lg)
        lg.news += News(lg.season, lg.day, "${h.last} vs. ${rv.last}: the rivalry gets a ${ProSeason.roundName(s)} series", true, -1, "rival",
            "The class rivals meet with a season on the line. Head to head: $w-$l for ${h.last}. " +
                "Playoff series: ${lg.road?.rivalSeriesW ?: 0}-${lg.road?.rivalSeriesL ?: 0}.", "Hoops Wire", rv.teamId, rv.id)
    }

    // ---------- the combine ----------

    /** His combine beside yours, measured once you've done yours (his own numbers, from his body and ratings). */
    fun combine(lg: League): CombineResult? {
        val r = lg.road ?: return null
        r.rivalCombine?.let { return it }
        if (r.combine == null) return null
        val rv = Rival.player(lg) ?: return null
        val saved = Rng.r
        Rng.r = kotlin.random.Random(rv.id * 104729L + r.combineSeason)
        val c = runCatching { Combine.measure(rv) }.getOrNull()
        Rng.r = saved
        r.rivalCombine = c
        return c
    }

    // ---------- the comparison ----------

    private fun count(p: Player, award: String) = p.awards.count { it.substringAfter(' ') == award }

    private fun hasPro(lg: League, p: Player) = p.career.any { it.cls == PRO_YEAR } || (lg.pro && p.teamId >= 0 && p.stats.gp > 0)

    /** Pro numbers only once both of you have them; until then, whole careers, college included. */
    private fun proOnly(lg: League): Boolean {
        val h = lg.hero ?: return false
        val rv = Rival.player(lg) ?: return false
        return hasPro(lg, h) && hasPro(lg, rv)
    }

    /** A note for the comparison when one of you isn't a pro yet. */
    fun mixNote(lg: League): String {
        if (proOnly(lg)) return ""
        val h = lg.hero ?: return ""
        val rv = Rival.player(lg) ?: return ""
        return when {
            hasPro(lg, h) && !hasPro(lg, rv) -> "Your pro numbers against his college numbers, until he turns pro."
            hasPro(lg, rv) && !hasPro(lg, h) -> "Your college numbers against his pro numbers, until you turn pro."
            else -> ""
        }
    }

    private fun side(lg: League, p: Player, hero: Boolean): Side {
        val r = lg.road!!
        val pro = p.career.filter { it.cls == PRO_YEAR }
        val inPro = proOnly(lg)
        val lines = (if (inPro) pro.map { it.s } else p.career.map { it.s }).toMutableList()
        // This season, until it's written into his career.
        if (p.teamId >= 0 && p.stats.gp > 0 && (if (inPro) pro else p.career).none { it.season == lg.season }) lines += p.stats
        val tot = StatLine().also { t -> lines.forEach { t.add(it) } }
        val gp = tot.gp.coerceAtLeast(1)
        val pick = p.awards.lastOrNull { it.substringAfter(' ').startsWith("Draft #") }?.substringAfter('#')?.toIntOrNull()
            ?: if (hero) r.draftPick.takeIf { it > 0 } ?: 0 else r.rivalPick
        val (w, l) = Rival.record(lg)
        val team = lg.teams.getOrNull(if (p.teamId >= 0) p.teamId else p.lastTeam)?.let { NbaRivalries.short(lg, it) } ?: ""
        return Side(
            p.id, p.name, p.last, team, pick, lines.count { it.gp > 0 }, tot.gp, tot.pts,
            tot.pts.toDouble() / gp, tot.reb.toDouble() / gp, tot.ast.toDouble() / gp,
            p.awards.count { it.endsWith(" Champion") }, count(p, "MVP"), count(p, "Finals MVP"), count(p, "All-Star"),
            if (hero) w else l, if (hero) r.rivalSeriesW else r.rivalSeriesL,
        )
    }

    /** You and him, side by side (null without a rival). */
    fun sides(lg: League): Pair<Side, Side>? {
        if (!on(lg)) return null
        val h = lg.hero ?: return null
        val rv = Rival.player(lg) ?: return null
        return side(lg, h, true) to side(lg, rv, false)
    }

    private fun score(s: Side) = s.rings * 12.0 + s.mvps * 14 + s.finalsMvps * 6 + s.allStars * 3 + s.duelWins * 1.0 + s.seriesWins * 4 + s.pts / 1000.0 * 2

    /** Your share of the legacy edge, 0 to 1 (0.5 dead even). */
    fun edge(lg: League): Double {
        val (a, b) = sides(lg) ?: return 0.5
        val x = score(a); val y = score(b)
        return if (x + y <= 0) 0.5 else x / (x + y)
    }

    private fun words(n: Int) = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten").getOrElse(n) { "$n" }

    /** Who's ahead, in one line: "Grant has the edge: two rings to one." */
    fun verdict(lg: League): String {
        val (a, b) = sides(lg) ?: return ""
        val e = edge(lg)
        val leader = if (e >= 0.5) a else b
        val trail = if (e >= 0.5) b else a
        if (abs(e - 0.5) < 0.04) return "Dead even. Nobody gets to claim this one yet."
        val why = when {
            leader.rings != trail.rings -> "${words(leader.rings)} ${if (leader.rings == 1) "ring" else "rings"} to ${words(trail.rings)}"
            leader.mvps != trail.mvps -> "${words(leader.mvps)} MVP${if (leader.mvps == 1) "" else "s"} to ${words(trail.mvps)}"
            leader.allStars != trail.allStars -> "${leader.allStars} All-Star selections to ${trail.allStars}"
            leader.seriesWins != trail.seriesWins -> "${leader.seriesWins} playoff series to ${trail.seriesWins}"
            leader.duelWins != trail.duelWins -> "${leader.duelWins}-${trail.duelWins} head to head"
            else -> "%,d career points to %,d".format(leader.pts, trail.pts)
        }
        return "${leader.last} has the edge: $why."
    }

    // ---------- who won the rivalry? ----------

    /** One of you has retired: the verdict, once, as a moment of its own. */
    fun finale(lg: League, heroRetired: Boolean) {
        val r = lg.road ?: return
        if (r.rivalVerdictDone || r.rivalId < 0) return
        val (a, b) = sides(lg) ?: return
        r.rivalVerdictDone = true
        val e = edge(lg)
        val won = e >= 0.5
        val even = abs(e - 0.5) < 0.04
        val head = when {
            even -> "Too close to call"
            won -> "${a.last} won the rivalry"
            else -> "${b.last} won the rivalry"
        }
        fun pair(x: Int, y: Int) = "$x–$y"
        val labels = mutableListOf("HEAD TO HEAD", "POINTS", "PPG", "ALL-STAR")
        val values = mutableListOf(pair(a.duelWins, b.duelWins), "%,d–%,d".format(a.pts, b.pts), "%.1f–%.1f".format(a.ppg, b.ppg), pair(a.allStars, b.allStars))
        if (a.rings + b.rings > 0) { labels += "RINGS"; values += pair(a.rings, b.rings) }
        if (a.mvps + b.mvps > 0) { labels += "MVP"; values += pair(a.mvps, b.mvps) }
        if (a.seriesWins + b.seriesWins > 0) { labels += "SERIES"; values += pair(a.seriesWins, b.seriesWins) }
        val leaving = if (heroRetired) a else b
        val why = verdict(lg).substringAfter(": ").trimEnd('.').replaceFirstChar { it.uppercase() }
        val letter = mutableListOf<String>()
        letter += if (heroRetired) "He was there at the start. Same class, same position, the same rankings with our names a line apart. I never once looked at a box score without looking for his line."
            else "${b.name} called it a career today, and the first thing I thought about wasn't the games. It was all the summers I spent in the gym because I knew he was in one too."
        letter += when {
            even -> "People want a winner. Honestly? We split it. We made each other."
            won -> "I'll say it once, because I earned it: I won this one. $why."
            else -> "I can count. $why. He got the better of it, and I'll carry that."
        }
        letter += "Every time he said something about me, I took it personally. Every time I answered, I meant it. That's what it was supposed to be."
        val tributes = listOf(
            Tribute(b.name, "Your rival", when {
                even -> "\"Nobody won. That's the truth. I needed him.\""
                won -> "\"He got me. Write it down. Just know he had to go through me to do it.\""
                else -> "\"I'll let the numbers talk. They always did.\""
            }, verified = true),
            Tribute("Hoops Wire", "Analysis", "${verdict(lg)} Over ${a.duelWins + b.duelWins} head-to-head meetings, ${a.last} went ${a.duelWins}-${b.duelWins}."),
            Tribute("The Hoops Show", "TV", "\"You can't tell the story of this era without both of them. But the debate's over: ${if (even) "call it a tie" else head}.\""),
        )
        Farewell.show(lg, Ceremony(
            "retire", "THE RIVALRY", "Who won the rivalry?", "$head · ${a.name} vs. ${b.name}",
            lg.hero?.let { if (it.teamId >= 0) it.teamId else it.lastTeam } ?: -1, lg.hero?.number ?: 0,
            labels, values, if (heroRetired) "In your words" else "On ${leaving.last}", letter, tributes,
            listOf("$head: ${a.last} and ${b.last}, a rivalry for the ages", verdict(lg)),
            badge = "${a.last} vs. ${b.last}",
        ))
        lg.news += News(lg.season, lg.day, "Who won the rivalry? $head", true, -1, "rival",
            "${verdict(lg)} Head to head ${a.duelWins}-${b.duelWins}; playoff series ${a.seriesWins}-${b.seriesWins}.", "Hoops Wire")
    }

    /** The rival retired before you. */
    fun rivalRetired(lg: League) {
        val rv = Rival.player(lg) ?: return
        val h = lg.hero ?: return
        Media.post(lg, rv.name, handle(rv), "rival", "That's it for me. To everybody who pushed me, especially @${handle(h)}: thank you. You made me better.", Media.likes(lg, 0.05), verified = true)
        finale(lg, heroRetired = false)
    }
}
