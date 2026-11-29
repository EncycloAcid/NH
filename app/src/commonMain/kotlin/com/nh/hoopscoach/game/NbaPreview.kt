package com.nh.hoopscoach.game

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** A team's NBA projection from simulating the season: record, win range, seed and playoff odds. */
@Serializable
class NbaProj(
    val w: Int, val l: Int, val lo: Int, val hi: Int,
    /** Average conference finish. */
    val seed: Double,
    /** Odds: the No. 1 seed, a top-six seed, the play-in, the playoffs, each round won, the title. */
    val top: Double, val six: Double, val playIn: Double, val playoffs: Double,
    val second: Double, val confFinals: Double, val finals: Double, val title: Double,
    val median: Int? = null,
)

/** The NBA's preseason magazine. */
@Serializable
class NbaPreview(
    val season: Int,
    val proj: Map<Int, NbaProj>,
    val mvp: List<PoyOdds> = emptyList(),
    val roy: List<PoyOdds> = emptyList(),
    val dpoy: List<PoyOdds> = emptyList(),
    val sixth: List<PoyOdds> = emptyList(),
    val mip: List<PoyOdds> = emptyList(),
    var stories: List<Story> = emptyList(),
    val bold: List<String> = emptyList(),
    val headline: String = "",
    /** Last season by team: "52-30 · Lost in the second round". */
    val last: Map<Int, String> = emptyMap(),
    /** Last season's wins by team, for movement. */
    val lastWins: Map<Int, Int> = emptyMap(),
    /** The issue opens by itself once, at the start of the season. */
    var opened: Boolean = false,
    /** This year's three feature pages, the cover's lead story (null: the favorite) and the cover's design. */
    val features: List<Feature> = emptyList(),
    val cover: Story? = null,
    val coverStyle: Int = 0,
    /** The bold predictions as checkable calls (same order as [bold]), and how they went: 1 right, 0 wrong, -1 can't tell. */
    val calls: List<Call> = emptyList(),
    var graded: List<Int> = emptyList(),
    var outcomes: List<String> = emptyList(),
    /** The preseason TV page: the season's biggest questions, argued (see [PreviewDebates]). Filled in once if an older issue has none. */
    var debates: List<TvSegment> = emptyList(),
    val reports: Map<Int, TeamPreview> = emptyMap(),
    var regularActual: Map<Int, Int> = emptyMap(),
    /** The AI's editor's letter and your team report ([AiDesk]), when it wrote them, and who did. */
    var aiLetter: List<String> = emptyList(),
    var aiLetterBy: String = "",
    val aiReports: MutableMap<Int, String> = mutableMapOf(),
    /** Why the AI's letter didn't run, if it didn't. */
    var aiLetterWhy: String = "",
)

object NbaPreviews {
    const val SIMS = 400

    /** This season's issue, built now if there isn't one yet. */
    fun current(lg: League): NbaPreview? {
        val ps = lg.proState ?: return null
        ps.preview?.takeIf { it.season == lg.season }?.let { pv ->
            // An issue from before the TV page: its debates are filled in once.
            if (pv.debates.isEmpty()) pv.debates = runCatching { PreviewDebates.build(lg, pv) }.getOrDefault(emptyList())
            return pv
        }
        if (lg.phase == Phase.OFFSEASON) return ps.preview
        return build(lg).also { it.opened = true; ps.preview = it }
    }

    /** A player's last pro season, if he had one. */
    fun lastLine(lg: League, p: Player): SeasonLine? = p.career.lastOrNull { it.season == lg.season - 1 && it.cls == PRO_YEAR }

    /** How the magazine rates a player: his overall, plus a little for last season's scoring. */
    fun value(lg: League, p: Player) = p.ovr + (lastLine(lg, p)?.s?.ppg ?: 0.0) * 0.3

    /** The pick a rookie was taken with last summer, or null. */
    fun draftPick(lg: League, p: Player): Int? =
        p.awards.firstOrNull { it.startsWith("${lg.season - 1} Draft #") }?.substringAfter("#")?.toIntOrNull()

    /** Every team's last season, from its players' records. */
    private fun lastSeasons(lg: League): Map<Int, SeasonLine> {
        val out = HashMap<Int, SeasonLine>()
        for (p in lg.players) for (l in p.career) if (l.season == lg.season - 1 && l.cls == PRO_YEAR && l.teamId >= 0 && l.teamId !in out) out[l.teamId] = l
        return out
    }

    fun build(lg: League): NbaPreview {
        val ps = lg.proState!!
        val last = lastSeasons(lg)
        val games = ProLeague.seasonGames(lg).coerceAtLeast(1)
        val proj = simulate(lg)
        val active = lg.teams.flatMap { lg.rosterOf(it) }
        fun projW(p: Player) = proj[p.teamId]?.w ?: 41
        fun odds(cands: List<Pair<Player, Double>>, temp: Double, n: Int): List<PoyOdds> {
            val top = cands.sortedByDescending { it.second }.take(n)
            val max = top.maxOfOrNull { it.second } ?: 0.0
            val w = top.map { it.first to exp((it.second - max) / temp) }
            val sum = w.sumOf { it.second }.coerceAtLeast(1e-9)
            return w.map { PoyOdds(it.first.id, it.second / sum) }.sortedByDescending { it.p }
        }
        val mvp = odds(active.map { it to value(lg, it) + (projW(it) - games / 2.0) * 0.18 }, 2.6, 12)
        val roy = odds(active.filter { it.proYears == 0 }.map { it to it.ovr + (60 - (draftPick(lg, it) ?: 60)) * 0.04 }, 1.8, 10)
        val dpoy = odds(active.map { it to Ratings.defense(it) + it.ovr * 0.25 }, 2.0, 10)
        val sixth = odds(active.filter { p -> lg.rosterOf(lg.team(p.teamId)).sortedByDescending { it.ovr }.indexOf(p) in 5..8 }
            .map { it to it.ovr + (lastLine(lg, it)?.s?.ppg ?: 0.0) * 0.3 }, 1.8, 10)
        val mip = odds(active.filter { it.age <= 25 && it.proYears >= 1 && it.pot > it.ovr }.map { it to it.ovr * 0.6 + (it.pot - it.ovr) * 0.8 }, 2.0, 8)
        // Last season: this league's if it was played here, otherwise the real one (a league that starts from a real season).
        val hist = lg.teams.associateWith { NbaHistory.last(lg, it) }
        val lastText = lg.teams.mapNotNull { t ->
            hist[t]?.let { t.id to "${it.record} · ${it.result.replaceFirstChar { c -> c.uppercase() }}" }
                ?: last[t.id]?.let { t.id to "${it.w}-${it.l} · ${it.result.ifEmpty { "Missed playoffs" }}" }
        }.toMap()
        // Wins on this season's schedule, so a shortened season (1998-99's 50 games) compares fairly.
        val lastWins = lg.teams.associate { t ->
            t.id to (hist[t]?.let { y -> (y.w.toDouble() / (y.w + y.l).coerceAtLeast(1) * games).roundToInt() } ?: last[t.id]?.w ?: ps.lastWins[t.id] ?: -1)
        }
        val base = NbaPreview(lg.season, proj, mvp, roy, dpoy, sixth, mip, last = lastText, lastWins = lastWins,
            reports = PreviewWriting.pro(lg, proj))
        val editor = PreviewEditor(lg.season, base.reports)
        val topics = PreviewTopics.stories(lg, PreviewTopics.select(lg, pro = base), pro = base)
        val stories = (topics + storylines(lg, base).filter { s -> topics.none { it.teamId == s.teamId && (it.pid == s.pid || s.kicker in setOf("The favorite", "Wide open", "Title favorite")) } }).map { editor.story(it) }
        val (rawCover, style) = Features.nbaCover(lg, base, stories)
        val cover = rawCover?.let { editor.story(it, "the cover: ${it.head}") }
        val calls = bold(lg, base)
        return NbaPreview(
            lg.season, proj, mvp, roy, dpoy, sixth, mip,
            stories = stories, bold = calls.first.map { editor.text(it, "the bold picks") }, calls = calls.second, headline = cover?.head ?: headline(lg, base), last = lastText, lastWins = lastWins,
            features = Features.nba(lg, base).map { editor.feature(it) }, cover = cover, coverStyle = style,
            debates = runCatching { PreviewDebates.build(lg, base) }.getOrDefault(emptyList()),
            reports = base.reports,
        )
    }

    // ---------- the simulations ----------

    /** The projection now: games played count as they finished, the rest are simulated from current strength. */
    fun project(lg: League): Map<Int, NbaProj> = simulate(lg)

    /** The latest projection: the weekly one in season, otherwise the preseason one. */
    fun latest(lg: League): Map<Int, NbaProj> {
        val ps = lg.proState ?: return emptyMap()
        return ps.live.takeIf { it.isNotEmpty() && ps.liveDay > 0 } ?: ps.preview?.takeIf { it.season == lg.season }?.proj ?: emptyMap()
    }

    private fun simulate(lg: League, bias: DoubleArray? = null): Map<Int, NbaProj> {
        val n = lg.teams.size
        val rnd = kotlin.random.Random(lg.season * 6271L + n * 17L)
        val era = Eras.of(lg)
        val availability = lg.teams.associate { it.id to PreviewAvailability.loss(lg, it) }
        fun lean(t: Int) = (bias?.getOrNull(t) ?: 0.0) - availability.getValue(t)
        val elo = DoubleArray(n) { lg.team(it).elo + lean(it) }
        val reg = lg.games.filter { it.type == GameType.CONF || it.type == GameType.NONCONF }
        val home = IntArray(reg.size) { reg[it].home }
        val away = IntArray(reg.size) { reg[it].away }
        val pHome = DoubleArray(reg.size) { i -> val g = reg[i]; if (g.played) (if (g.hs > g.aws) 1.0 else 0.0) else Rankings.shift(Rankings.winProbFor(lg, g, g.home), lean(g.home) - lean(g.away)) }
        val played = IntArray(n)
        for (g in reg) { played[g.home]++; played[g.away]++ }
        val maxW = (played.maxOrNull() ?: 0) + 1
        val hist = Array(n) { IntArray(maxW) }
        val seedSum = DoubleArray(n)
        val top = IntArray(n); val six = IntArray(n); val pin = IntArray(n); val po = IntArray(n)
        val r2 = IntArray(n); val cf = IntArray(n); val fin = IntArray(n); val title = IntArray(n)
        val wins = IntArray(n)
        val confs = lg.teams.map { it.confId }.distinct().sorted()
        fun game(a: Int, b: Int, aHome: Boolean) = rnd.nextDouble() < Rankings.winProb(elo[a], elo[b], if (aHome) 1 else -1)
        // A series: the better seed [a] has home court (games 1, 2, 5 and 7).
        fun series(a: Int, b: Int, bestOf: Int): Int {
            val need = bestOf / 2 + 1
            var wa = 0; var wb = 0; var g = 0
            while (wa < need && wb < need) {
                if (game(a, b, g == 0 || g == 1 || g == 4 || g == 6)) wa++ else wb++
                g++
            }
            return if (wa == need) a else b
        }
        // Each simulated season every team gets its form for the year (see Rankings.SEASON_FORM_SD), less as the season goes on.
        val base = elo.copyOf()
        val left = reg.count { !it.played }.toDouble() / reg.size.coerceAtLeast(1)
        val sd = Rankings.SEASON_FORM_SD * kotlin.math.sqrt(left)
        val form = DoubleArray(n)
        repeat(SIMS) {
            for (t in 0 until n) { form[t] = Rankings.gauss(rnd) * sd; elo[t] = base[t] + form[t] }
            wins.fill(0)
            for (i in reg.indices) wins[if (rnd.nextDouble() < Rankings.shift(pHome[i], form[home[i]] - form[away[i]])) home[i] else away[i]]++
            for (t in 0 until n) hist[t][wins[t].coerceAtMost(maxW - 1)]++
            val champs = mutableListOf<Int>()
            for (c in confs) {
                val order = (0 until n).filter { lg.team(it).confId == c }.sortedByDescending { wins[it] + rnd.nextDouble() * 0.9 }
                order.forEachIndexed { i, t -> seedSum[t] += i + 1.0 }
                if (order.isEmpty()) continue
                top[order[0]]++
                order.take(6).forEach { six[it]++ }
                val field: List<Int> = if (era.playIn && order.size >= 10) {
                    order.subList(6, 10).forEach { pin[it]++ }
                    val a = order[6]; val b = order[7]
                    val seven = series(a, b, 1)
                    val loser = if (seven == a) b else a
                    val nine = series(order[8], order[9], 1)
                    val eight = series(loser, nine, 1)
                    order.take(6) + seven + eight
                } else {
                    var size = 1
                    while (size * 2 <= minOf(8, order.size)) size *= 2
                    order.take(size)
                }
                field.forEach { po[it]++ }
                // Bracket: 1 v 8 and 4 v 5 on one side, 2 v 7 and 3 v 6 on the other.
                val pairs = when (field.size) { 8 -> listOf(0 to 7, 3 to 4, 1 to 6, 2 to 5); 4 -> listOf(0 to 3, 1 to 2); 2 -> listOf(0 to 1); else -> emptyList() }
                if (pairs.isEmpty()) { champs += field.firstOrNull() ?: continue; continue }
                var round = pairs.map { (x, y) -> series(field[x], field[y], if (field.size == 8) era.firstRoundBestOf else 7) }
                round.forEach { if (field.size == 8) r2[it]++ }
                if (field.size == 4) round.forEach { cf[it]++ }
                val seedOf = field.withIndex().associate { (i, t) -> t to i }
                while (round.size > 1) {
                    round = round.chunked(2).map { (x, y) -> if (seedOf.getValue(x) <= seedOf.getValue(y)) series(x, y, 7) else series(y, x, 7) }
                    if (round.size == 2) round.forEach { cf[it]++ }
                }
                fin[round[0]]++
                champs += round[0]
            }
            if (champs.size == 2) {
                val (x, y) = champs
                title[if (wins[x] >= wins[y]) series(x, y, 7) else series(y, x, 7)]++
            } else champs.firstOrNull()?.let { title[it]++ }
        }
        val sims = SIMS.toDouble()
        fun pct(t: Int, q: Double): Int {
            var acc = 0
            for (w in 0 until maxW) { acc += hist[t][w]; if (acc >= SIMS * q) return w }
            return maxW - 1
        }
        return (0 until n).associateWith { t ->
            val mean = (0 until maxW).sumOf { it * hist[t][it] } / sims
            val w = mean.roundToInt().coerceIn(0, played[t])
            NbaProj(w, played[t] - w, pct(t, 0.1), pct(t, 0.9), seedSum[t] / sims,
                top[t] / sims, six[t] / sims, pin[t] / sims, po[t] / sims, r2[t] / sims, cf[t] / sims, fin[t] / sims, title[t] / sims, pct(t, 0.5))
        }
    }

    // ---------- the writing ----------

    private fun <T> pick(lg: League, salt: Int, vararg options: T): T =
        options[kotlin.random.Random(lg.season * 1_000_033L + salt).nextInt(options.size)]

    private fun pct(v: Double) = Previews.pct(v)

    /** "the Spurs'", "the Heat's". */
    fun possessive(name: String) = if (name.endsWith("s")) "$name'" else "$name's"

    /** Years as a list: "1996, 1997 and 1998". */
    private fun listOf(years: List<Int>) = if (years.size <= 1) years.joinToString() else years.dropLast(1).joinToString(", ") + " and " + years.last()

    /** Last season's record, with its full-schedule pace when the season was short (1998-99 had 50 games). */
    private fun lastRecord(lg: League, pv: NbaPreview, t: Team): String {
        val rec = pv.last[t.id]?.substringBefore(" ·") ?: return "${pv.lastWins[t.id]} wins"
        val (w, l) = rec.split("-").mapNotNull { it.trim().toIntOrNull() }.let { (it.getOrNull(0) ?: 0) to (it.getOrNull(1) ?: 0) }
        return if (abs(w + l - ProLeague.seasonGames(lg)) > 5) "$rec (a ${pv.lastWins[t.id]}-win pace over a full season)" else rec
    }

    /** How often, in words: "almost every season", "about one season in six". */
    fun often(p: Double): String = when {
        p >= 0.97 -> "almost every season"
        p >= 0.85 -> "nine seasons in ten"
        p >= 0.7 -> "three seasons in four"
        p >= 0.55 -> "about two seasons in three"
        p >= 0.42 -> "about half the time"
        p >= 0.3 -> "about one season in three"
        p >= 0.22 -> "about one season in four"
        p >= 0.15 -> "about one season in six"
        p >= 0.09 -> "about one season in ten"
        p >= 0.04 -> "about one season in twenty"
        p >= 0.01 -> "once in a long while"
        else -> "almost never"
    }

    /** "a 12% chance", "an 8% chance", "almost no chance". */
    fun chance(v: Double): String {
        if (v < 0.005) return "almost no chance"
        val n = (v * 100).roundToInt().coerceIn(1, 99)
        return (if (n == 8 || n == 11 || n == 18 || n in 80..89) "an " else "a ") + "$n% chance"
    }
    private fun f1(v: Double) = "%.1f".format(v)

    fun ranked(lg: League, pv: NbaPreview): List<Team> =
        lg.teams.sortedWith(compareByDescending<Team> { pv.proj[it.id]?.title ?: 0.0 }.thenByDescending { pv.proj[it.id]?.w ?: 0 })

    /** Power rankings: projected wins, then title odds. */
    fun power(lg: League, pv: NbaPreview): List<Team> =
        lg.teams.sortedWith(compareByDescending<Team> { pv.proj[it.id]?.w ?: 0 }.thenByDescending { pv.proj[it.id]?.title ?: 0.0 }.thenByDescending { it.elo })

    fun star(lg: League, t: Team): Player? = lg.rosterOf(t).maxByOrNull { value(lg, it) }

    /** The best players who changed teams since last season, and how they got there. */
    fun newHomes(lg: League): List<Triple<Player, Team, String>> {
        val ps = lg.proState ?: return emptyList()
        val trades = ps.trades.filter { it.season == lg.season - 1 && it.offseason }
        return lg.teams.flatMap { lg.rosterOf(it) }.mapNotNull { p ->
            val l = lastLine(lg, p) ?: return@mapNotNull null
            if (l.teamId < 0 || l.teamId == p.teamId) return@mapNotNull null
            val how = if (trades.any { p.name in it.toA || p.name in it.toB }) "traded" else "signed"
            Triple(p, lg.team(l.teamId), how)
        }.sortedByDescending { value(lg, it.first) }
    }

    private fun headline(lg: League, pv: NbaPreview): String {
        val top = ranked(lg, pv).first()
        val o = pv.proj.getValue(top.id)
        val champ = NbaHistory.finalists(lg, lg.season - 1).first?.id
        val second = ranked(lg, pv).getOrNull(1)
        return when {
            champ == top.id && TitleDefense.streak(lg, top, lg.season - 1) >= 2 -> pick(lg, 1, "Three-peat?", "Can anyone stop them?", "The dynasty question", "Is this a dynasty?", "Three straight?")
            champ == top.id -> pick(lg, 1, "Run it back", "Repeat?", "The champs are still the team to beat", "Defending the throne", "Back for more", "Once more, with feeling")
            second != null && o.title - pv.proj.getValue(second.id).title < 0.04 && o.title >= 0.12 -> pick(lg, 4, "Two-horse race", "${top.name.substringAfterLast(' ')} vs. ${second.name.substringAfterLast(' ')}", "Clash of contenders")
            o.title < 0.16 -> pick(lg, 2, "Wide open", "Anyone's title", "No favorite", "Pick a team, any team", "Chaos season", "Nobody's safe")
            else -> pick(lg, 3, "The team to beat", "Chasing the ${top.name.substringAfterLast(' ')}", "Built for June", "Everyone else is playing for second", "The hunted", "Everybody's target", "Front-runner")
        }
    }

    fun storylines(lg: League, pv: NbaPreview): List<Story> {
        val ps = lg.proState ?: return emptyList()
        val out = mutableListOf<Story>()
        val ranked = ranked(lg, pv)
        fun pr(t: Team) = pv.proj.getValue(t.id)
        val top = ranked[0]
        val to = pr(top)
        // Last season's finalists: this league's, or the real ones in a league's first season.
        val (lastChamp, lastRunner) = NbaHistory.finalists(lg, lg.season - 1)
        val champId = lastChamp?.id ?: -1
        val contenders = ranked.count { pr(it).title >= 0.05 }
        val topStar = star(lg, top)
        out += if (to.title >= 0.16) Story(
            "The favorite",
            pick(lg, 10, "The ${top.name} are the team to beat", "Everyone is chasing the ${top.name}", "The title is the ${possessive(top.name)} to lose"),
            (if (champId == top.id) "The defending champions start where they finished. " else "") +
                "The ${top.name} have a ${pct(to.title)} title chance and a ${pct(to.finals)} chance of reaching the Finals" +
                (ranked.getOrNull(1)?.let { "; nobody else's title chance is higher than ${pct(pr(it).title)} (the ${it.name})." } ?: ".") +
                " " + Takes.nba(lg, pv, top, 2, from = 1),
            top.id, topStar?.id ?: -1,
        ) else Story(
            "Wide open",
            pick(lg, 11, "No team stands above the rest", "It's anyone's title", "A season without a favorite"),
            "Our favorite, the ${top.name}, have only a ${pct(to.title)} title chance, and $contenders teams have at least a 5% shot. The ${ranked[1].name} and ${ranked[2].name} are right there.",
            top.id,
        )
        reportCard(lg, pv)?.let { out += it }
        // The user's player and his team.
        val hero = lg.playerOrNull(lg.heroId)?.takeIf { it.teamId >= 0 }
        if (hero != null) {
            val ht = lg.team(hero.teamId)
            val l = lastLine(lg, hero)
            val rank = lg.rosterOf(ht).sortedByDescending { it.ovr }.indexOf(hero) + 1
            val mvpRank = pv.mvp.indexOfFirst { it.pid == hero.id }
            val royRank = pv.roy.indexOfFirst { it.pid == hero.id }
            out += Story(
                "Spotlight",
                when {
                    hero.proYears == 0 -> pick(lg, 20, "${hero.name}'s rookie year", "Welcome to the league, ${hero.name}")
                    mvpRank in 0..2 -> pick(lg, 21, "${hero.name} chases the MVP", "Is this ${hero.name}'s league now?")
                    else -> pick(lg, 22, "Year ${hero.proYears + 1} for ${hero.name}", "All eyes on ${hero.name}")
                },
                buildString {
                    append(if (l != null) "${hero.name} averaged ${f1(l.s.ppg)} points, ${f1(l.s.rpg)} rebounds and ${f1(l.s.apg)} assists last season. " else "${hero.name} starts his pro career with the ${ht.name}. ")
                    append(when (rank) { 1 -> "He's the ${possessive(ht.name)} best player"; in 2..3 -> "He's one of the ${possessive(ht.name)} top three players"; in 4..5 -> "He projects as a starter"; else -> "He'll have to earn his minutes" })
                    append(when {
                        mvpRank >= 0 -> ", and he's No. ${mvpRank + 1} in our MVP odds at ${pct(pv.mvp[mvpRank].p)}."
                        royRank >= 0 -> ", and he's No. ${royRank + 1} in our Rookie of the Year odds at ${pct(pv.roy[royRank].p)}."
                        else -> "."
                    })
                    append(" Our projection: ${Analysis.project(lg, hero)}.")
                    // What else is new around him: his shoe, his jersey.
                    lg.road?.shoe?.let { d -> append(" His ${Shoes.shoeName(lg, d)} ${if (d.sales.isEmpty()) "drops this season" else "is on shelves"}.") }
                    if (lg.jerseySeason == lg.season - 1) Jerseys.rank(lg, hero).takeIf { it > 0 }?.let { append(" His jersey was No. $it in sales last season.") }
                },
                ht.id, hero.id,
            )
            val r = lg.road
            val town = Hometown.city(lg)
            if (Hometown.active(lg)) out += Story(
                "Hometown kid",
                pick(lg, 23, "The kid from $town", "$town's own", "Home, for real"),
                "${hero.name} grew up in $town, and now he plays for its team. " +
                    "We give the ${ht.name} ${pct(pr(ht).playoffs)} to make the playoffs and ${chance(pr(ht).title)} to win it all. " +
                    "Expect the loudest building in the league when he gets going: the home crowd is worth a few points to a hometown kid, and every night is a homecoming.",
                ht.id, hero.id,
            )
            if (r != null && r.farewellSeason == lg.season) out += Story(
                "One last ride",
                pick(lg, 24, "${hero.name}'s farewell season", "One more time around the league", "The last ride"),
                "${hero.name} says this is it: " + (if (hero.proYears > 0) "${hero.proYears} seasons in, this one's the last. " else "this season is his last. ") + "Every road arena on the schedule gets one more look, and most will have something for him. " +
                    "Does he go out with a ring? We give the ${ht.name} ${chance(pr(ht).title)}.",
                ht.id, hero.id,
            )
            if (r != null && r.comebackSeason in (lg.season - 1)..lg.season) out += Story(
                "The comeback",
                pick(lg, 25, "${hero.name} is back", "Unretired", "Not done yet"),
                "He walked away, and then he didn't. ${hero.name}, ${hero.age}, is back with the ${ht.name}. " +
                    (l?.let { "Last time out he averaged ${f1(it.s.ppg)} points. " } ?: "") + "Our projection: ${Analysis.project(lg, hero)}.",
                ht.id, hero.id,
            )
        }
        val u = lg.user
        val uo = pr(u)
        out += Story(
            "Your team",
            when {
                uo.title >= 0.12 -> pick(lg, 30, "The ${u.name} are built to win now", "Title or bust for the ${u.name}", "All in for the ${u.name}", "The ${u.name} want a ring")
                uo.playoffs >= 0.7 -> pick(lg, 31, "The ${u.name} should be a playoff team", "A playoff push for the ${u.name}", "Postseason or bust for the ${u.name}", "The ${u.name} want a top-six seed")
                uo.playoffs >= 0.35 -> pick(lg, 32, "The ${u.name} are on the bubble", "Play-in or bust?", "Every game counts for the ${u.name}", "The ${u.name} are fighting for a spot")
                else -> pick(lg, 33, "A rebuilding year for the ${u.name}", "The ${u.name} are playing for the future", "Patience for the ${u.name}", "The ${u.name} are building something")
            },
            "We project the ${u.name} at ${uo.w}-${uo.l} (${uo.lo} to ${uo.hi} wins), around the ${Previews.ordinal(uo.seed.roundToInt())} seed in the ${lg.conf(u.confId).name}. " +
                "They make the playoffs ${often(uo.playoffs)}" +
                (if (uo.confFinals >= 0.05) ", reach the conference finals ${often(uo.confFinals)}" else "") +
                (if (uo.title >= 0.01) " and win it all ${often(uo.title)}." else ", and a title would be a shock.") +
                (if (u.id == top.id) "" else " " + Takes.nba(lg, pv, u, 2, from = 1)),
            u.id,
        )
        // The defending champion.
        if (champId >= 0 && champId != top.id) {
            val c = lg.team(champId)
            val co = pr(c)
            out += Story(
                "The champs",
                if (co.title >= 0.1) pick(lg, 40, "Can the ${c.name} repeat?", "The ${c.name} go for two", "Back-to-back for the ${c.name}?", "The ${c.name} want two") else pick(lg, 41, "The ${c.name} defend their crown", "Life after the title for the ${c.name}", "The champs are back", "The ${c.name} wear the target"),
                "The defending champions project at ${co.w}-${co.l}, with ${chance(co.title)} to win it all again and ${pct(co.finals)} odds to get back to the Finals.",
                c.id,
            )
        }
        // The summer's biggest move.
        newHomes(lg).firstOrNull()?.let { (p, from, how) ->
            val t = lg.team(p.teamId)
            val l = lastLine(lg, p)
            out += Story(
                if (how == "traded") "Blockbuster" else "Free agency",
                pick(lg, 50, "${p.name} has a new home", "${p.name} joins the ${t.name}", "The summer belonged to the ${t.name}"),
                "${p.name} ${if (how == "traded") "was traded" else "signed"} from the ${from.name} to the ${t.name}" +
                    (l?.let { " after averaging ${f1(it.s.ppg)} points a game" } ?: "") + ". With him, we project the ${t.name} at ${pr(t).w}-${pr(t).l} and give them ${chance(pr(t).playoffs)} to make the playoffs.",
                t.id, p.id,
            )
        }
        // The top pick.
        lg.teams.flatMap { lg.rosterOf(it) }.firstOrNull { draftPick(lg, it) == 1 }?.let { p ->
            val t = lg.team(p.teamId)
            val roy = pv.roy.firstOrNull { it.pid == p.id }?.p ?: 0.0
            out += Story(
                "The No. 1 pick",
                pick(lg, 60, "${p.name} arrives", "The ${t.name} get their man", "Meet ${p.name}"),
                "The No. 1 pick in the draft, ${p.name} (${p.posLabel}${p.highSchool.takeIf { it.isNotEmpty() }?.let { ", $it" } ?: ""}) starts his career with the ${t.name}. We give him ${chance(roy)} at Rookie of the Year.",
                t.id, p.id,
            )
        }
        // The MVP race.
        pv.mvp.firstOrNull()?.let { o ->
            val p = lg.player(o.pid)
            val rest = pv.mvp.drop(1).take(2).mapNotNull { x -> lg.playerOrNull(x.pid)?.let { "${it.name} (${pct(x.p)})" } }
            out += Story(
                "MVP race",
                pick(lg, 70, "${p.name} leads the MVP race", "The MVP is ${p.last}'s to lose", "The race starts with ${p.name}"),
                "${p.name} of the ${lg.team(p.teamId).name} heads our MVP odds at ${pct(o.p)}" + (if (rest.isNotEmpty()) ", ahead of ${rest.joinToString(" and ")}." else ".") +
                    " We project ${Analysis.project(lg, p)} for him." +
                    (NbaHistory.lastMvp(lg)?.let { m -> if (m == p.name) " He won it last season too: a repeat would put him in rare company." else " Last season's MVP, $m, " +
                        (pv.mvp.indexOfFirst { lg.playerOrNull(it.pid)?.name == m }.takeIf { it >= 0 }?.let { "starts No. ${it + 1} on our board." } ?: "isn't in our top 12 this time.") } ?: ""),
                p.teamId, p.id,
            )
        }
        // A new coach.
        ps.staffMoves.firstNotNullOfOrNull { line -> lg.teams.firstOrNull { line.startsWith("The ${it.name} fire") }?.let { it to line } }?.let { (t, line) ->
            out += Story(
                "New coach",
                pick(lg, 80, "A new voice for the ${t.name}", "The ${t.name} start over on the bench", "New coach, new rules for the ${t.name}", "Fresh start on the bench for the ${t.name}", "The ${t.name} hand the clipboard to someone new"),
                "$line. We project ${pr(t).w}-${pr(t).l} in year one.",
                t.id,
            )
        }
        // Risers and fallers against last season's wins.
        val moves = lg.teams.mapNotNull { t -> pv.lastWins[t.id]?.takeIf { it >= 0 }?.let { t to pr(t).w - it } }
        moves.maxByOrNull { it.second }?.takeIf { it.second >= 8 }?.let { (t, d) ->
            out += Story(
                "On the rise",
                pick(lg, 90, "The ${t.name} take a leap", "From ${pv.lastWins[t.id]} wins to ${pr(t).w}?"),
                "The ${t.name} went ${lastRecord(lg, pv, t)} last season. We project ${pr(t).w}-${pr(t).l}, $d more wins, and give them ${chance(pr(t).playoffs)} to make the playoffs. " +
                    Takes.nba(lg, pv, t, 1, from = 1),
                t.id,
            )
        }
        moves.minByOrNull { it.second }?.takeIf { it.second <= -8 }?.let { (t, d) ->
            out += Story(
                "Falling back",
                pick(lg, 100, "Trouble for the ${t.name}", "The ${t.name} take a step back", "Questions for the ${t.name}", "The ${t.name} slip", "A long year for the ${t.name}?"),
                "${lastRecord(lg, pv, t).replaceFirstChar { it.uppercase() }} last season, ${pr(t).w}-${pr(t).l} in our projection (${-d} fewer wins), and the playoffs ${often(pr(t).playoffs)}. " +
                    Takes.nba(lg, pv, t, 1, from = 1),
                t.id,
            )
        }
        // A veteran's last runs.
        lg.teams.flatMap { lg.rosterOf(it) }.filter { it.age >= 35 && it.id != lg.heroId }.maxByOrNull { value(lg, it) }?.let { p ->
            out += Story(
                "Still going",
                pick(lg, 110, "One more run for ${p.name}", "${p.name} isn't done yet", "The last dance for ${p.name}?", "Father Time vs. ${p.name}"),
                "${p.name} is ${p.age} and still rated ${Ratings.shownPro(p.ovr)} on our board" + (lastLine(lg, p)?.let { ", after ${f1(it.s.ppg)} points a game last season" } ?: "") + ". " +
                    pr(lg.team(p.teamId)).let { o -> when {
                        o.title >= 0.08 -> "The ${lg.team(p.teamId).name} are a real contender with him: a title ${often(o.title)}."
                        o.playoffs >= 0.6 -> "He keeps the ${lg.team(p.teamId).name} in the playoff picture; a deep run would be his last word."
                        else -> "The ${lg.team(p.teamId).name} aren't contending, so this is about the milestones and the mentoring."
                    } },
                p.teamId, p.id,
            )
        }
        // History: a rematch of last June, a dynasty, or a contender's long wait.
        run {
            val recent = (1..4).mapNotNull { k -> NbaHistory.finalists(lg, lg.season - k).first?.let { lg.season - k to it } }
            val dynasty = recent.groupBy { it.second.id }.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 2 }
            val rematch = lastChamp != null && lastRunner != null && lastChamp.confId != lastRunner.confId &&
                pr(lastChamp).finals >= 0.15 && pr(lastRunner).finals >= 0.15
            val waiting = ranked.take(6).filter { pr(it).title >= 0.06 }.map { it to NbaHistory.titles(lg, it) }
                .maxByOrNull { (_, ts) -> if (ts.isEmpty()) 999 else lg.season - ts.last() }
            when {
                dynasty != null -> {
                    val t = lg.team(dynasty.key)
                    val years = dynasty.value.map { it.first }.sorted()
                    val all = NbaHistory.titleWords(NbaHistory.titles(lg, t).size)
                    out += if (pr(t).title >= 0.05) Story("History", pick(lg, 190, "Is the ${t.name.substringAfterLast(' ')} dynasty still going?", "${years.size} titles in ${lg.season - years.first()} years", "The ${t.name}, again?"),
                        "The ${t.name} won it all in ${listOf(years)}, $all in all. " +
                            "This season we give them ${pct(pr(t).title)}" + (if (t.id == top.id) ", the best odds in the league." else ", behind the ${top.name} (${pct(to.title)})."),
                        t.id)
                    else Story("History", pick(lg, 194, "Life after the dynasty", "The ${t.name.substringAfterLast(' ')} start over"),
                        "The ${t.name} won it all in ${listOf(years)}. That team is gone: we project ${pr(t).w}-${pr(t).l} and the playoffs ${often(pr(t).playoffs)}. " +
                            "The title runs through the ${top.name} now (${pct(to.title)}).",
                        t.id)
                }
                rematch -> out += Story("History", pick(lg, 191, "A Finals rematch?", "${lastChamp!!.name.substringAfterLast(' ')}-${lastRunner!!.name.substringAfterLast(' ')}, part two?"),
                    "Last June the ${lastChamp!!.name} beat the ${lastRunner!!.name} for the title. Both have a chance to return to the Finals " +
                        "(${pct(pr(lastChamp).finals)} and ${pct(pr(lastRunner).finals)}), and they meet again ${often(pr(lastChamp).finals * pr(lastRunner).finals * 1.6)}.",
                    lastChamp.id)
                waiting != null -> {
                    val (t, ts) = waiting
                    out += Story("History",
                        if (ts.isEmpty()) pick(lg, 192, "The ${t.name} have never won it all", "Still chasing a first title", "No banner yet for the ${t.name}", "Is this the year for the ${t.name}?", "The ${t.name} want their first") else pick(lg, 193, "${lg.season - ts.last()} years and counting", "The ${t.name} want to end the wait"),
                        (if (ts.isEmpty()) "The franchise has never won a championship. " else "The ${t.name}' last title came in ${ts.last()}, ${NbaHistory.titleWords(ts.size)} in all. ") +
                            "This team has a real chance to change that: a title ${often(pr(t).title)}" +
                            (NbaHistory.playoffStreak(lg, t).takeIf { it >= 3 }?.let { ", and it's made the playoffs $it years in a row." } ?: "."),
                        t.id)
                }
            }
        }
        // Stories that rotate from season to season: each gets a score for how much of a story it is this
        // year, and the four biggest make the issue (with a little luck, so close calls vary).
        val extra = mutableListOf<Story>()
        val scores = HashMap<Story, Double>()
        fun scored(st: Story, score: Double) { extra += st; scores[st] = score }
        fun nick(team: Team) = team.name.substringAfterLast(' ')
        val turnovers = lg.teams.associateWith { Analysis.turnover(lg, it) }
        // Last season's best-selling jerseys.
        if (lg.jerseySeason == lg.season - 1) Jerseys.top(lg).take(3).takeIf { it.size == 3 }?.let { j ->
            scored(Story("Best-sellers", pick(lg, 310, "Whose jersey are you buying?", "The jerseys everyone wanted", "Last year's best-sellers"),
                "Last season's top-selling jerseys: ${j.mapIndexed { i, p -> "${i + 1}. ${p.name}" + (lg.teams.getOrNull(p.teamId)?.let { " (${it.name})" } ?: "") }.joinToString(", ")}. " +
                    "Scoring sells, winning sells, and so does a big market." + (if (j.any { it.id == lg.heroId }) " One of them is ${lg.hero?.name}." else ""),
                j[0].teamId, j[0].id), 4.5)
        }
        // New look: the contender, or near-contender, that changed the most.
        turnovers.entries.filter { it.value != null && pr(it.key).playoffs >= 0.25 }.minByOrNull { it.value!!.returning }?.let { (t, tv) ->
            if (tv != null && tv.returning <= 0.55) scored(Story("New look", pick(lg, 300, "A whole new ${nick(t)} team", "The ${t.name} start over on the fly", "Meet the new ${t.name}"),
                "Only ${pct(tv.returning)} of last season's minutes are back in ${t.school}. " +
                    (tv.departures.take(2).takeIf { it.isNotEmpty() }?.let { d -> "Gone: ${d.joinToString(" and ") { "${it.first.name} (${f1(it.second.s.ppg)} points, now with the ${if (it.first.teamId >= 0) nick(lg.team(it.first.teamId)) else "free-agent pool"})" }}. " } ?: "") +
                    (tv.arrivals.sortedByDescending { it.ovr }.take(3).takeIf { it.isNotEmpty() }?.let { a -> "In: ${a.joinToString(", ") { it.name }}. " } ?: "") +
                    "We project ${pr(t).w}-${pr(t).l}; chemistry is the one thing our model can't see.",
                t.id), (1 - tv.returning) * 10 + 1)
        }
        // Run it back: a contender that kept everyone.
        turnovers.entries.filter { it.value != null && pr(it.key).title >= 0.03 }.maxByOrNull { it.value!!.returning }?.let { (t, tv) ->
            if (tv != null && tv.returning >= 0.8) scored(Story("Continuity", pick(lg, 301, "The ${t.name} ran it back", "Same team, higher expectations", "Nobody left ${t.school}"),
                "The ${t.name} return ${pct(tv.returning)} of last season's minutes, the most of any contender. " +
                    "Last season: ${lastRecord(lg, pv, t)}. This season: ${pr(t).w}-${pr(t).l} in our projection and a title ${often(pr(t).title)}. " +
                    "Teams that stay together usually get a little better; the question is whether last year's ceiling was high enough.",
                t.id), tv.returning * 8)
        }
        // A closing window: the oldest contender.
        lg.teams.filter { pr(it).title >= 0.05 }.maxByOrNull { Analysis.rotationAge(lg, it) }?.let { t ->
            val age = Analysis.rotationAge(lg, t)
            if (age >= 29.5) scored(Story("The window", pick(lg, 302, "Now or never for the ${t.name}", "The clock is ticking in ${t.school}", "One more run?"),
                "The ${possessive(t.name)} top eight average ${f1(age)} years old, the oldest of the contenders. " +
                    "We give them ${pct(pr(t).title)} this season; the odds shrink every year a rotation like that gets older.",
                t.id), (age - 28) * 2.2)
        }
        // A youth movement.
        lg.teams.minByOrNull { Analysis.rotationAge(lg, it) }?.let { t ->
            val age = Analysis.rotationAge(lg, t)
            val kid = lg.rosterOf(t).filter { it.age <= 23 }.maxByOrNull { it.pot }
            if (age <= 25.5) scored(Story("Youth movement", pick(lg, 303, "The kids are in charge in ${t.school}", "The youngest team in the league", "Growing up in public"),
                "The ${possessive(t.name)} top eight average ${f1(age)} years old, the youngest in the league. " +
                    (kid?.let { "${it.name} (${it.age}) has the team's highest ceiling, ${Ratings.shownPro(it.pot)} on our board. " } ?: "") +
                    "We project ${pr(t).w}-${pr(t).l}. The wins matter less than how fast they grow.",
                t.id, kid?.id ?: -1), (26 - age) * 2.5)
        }
        // On paper: the best offense, the best defense, and the gap between them.
        run {
            val bestO = lg.teams.maxByOrNull { Analysis.offense(lg, it) }
            val bestD = lg.teams.maxByOrNull { Analysis.defense(lg, it) }
            if (bestO != null && bestD != null) {
                val oRankOfD = Analysis.rank(lg.teams, bestD) { Analysis.offense(lg, it) }
                val dRankOfO = Analysis.rank(lg.teams, bestO) { Analysis.defense(lg, it) }
                if (bestO.id == bestD.id) scored(Story("On paper", pick(lg, 304, "The ${nick(bestO)} have it all", "Best offense, best defense", "No weakness in ${bestO.school}"),
                    "On paper the ${bestO.name} have the league's best offense and its best defense. Teams built like that win titles: we give them ${pct(pr(bestO).title)}.",
                    bestO.id), 7.0)
                else scored(Story("On paper", pick(lg, 305, "Offense vs. defense", "The ${nick(bestO)} score; the ${nick(bestD)} stop you", "Two ways to win"),
                    "The ${bestO.name} have the league's best offense on paper, and their defense ranks ${Previews.ordinal(dRankOfO)}. " +
                        "The ${bestD.name} are the opposite: the best defense and the ${Previews.ordinal(oRankOfD)}-ranked offense. " +
                        "We have them at ${pr(bestO).w} and ${pr(bestD).w} wins" + (if (bestO.confId == bestD.confId) ", in the same conference." else "."),
                    bestO.id), 4.5 + (dRankOfO + oRankOfD) / 10.0)
            }
        }
        // Summer winners and losers: who added the most talent, and who lost the most.
        run {
            fun netAdd(tv: Analysis.Turnover) = tv.arrivals.filter { lastLine(lg, it) != null || draftPick(lg, it) != null }.sumOf { (it.ovr - 76).coerceAtLeast(0) } -
                tv.departures.sumOf { (it.first.ovr - 76).coerceAtLeast(0) }
            val nets = turnovers.entries.mapNotNull { (t, tv) -> tv?.let { t to netAdd(it) } }
            nets.maxByOrNull { it.second }?.takeIf { it.second >= 8 }?.let { (t, n) ->
                val tv = turnovers[t]!!
                val adds = tv.arrivals.filter { lastLine(lg, it) != null }.sortedByDescending { it.ovr }.take(3)
                val was = pv.lastWins[t.id]?.takeIf { it >= 0 }
                scored(Story("Summer winner", pick(lg, 306, "The ${t.name} won the summer", "The ${t.name} reloaded", "Nobody had a better offseason"),
                    "The ${t.name} added " + (if (adds.isEmpty()) "more talent than anyone" else adds.joinToString(", ") { a ->
                        "${a.name} (${lastLine(lg, a)?.let { "${f1(it.s.ppg)} points last season" } ?: "a rookie"})" }) + ". " +
                        (if (was != null) "Last season they won $was; we project ${pr(t).w} now" else "We project ${pr(t).w} wins") + ", with the playoffs ${often(pr(t).playoffs)}.",
                    t.id, adds.firstOrNull()?.id ?: -1), 4.0 + n / 6.0)
            }
            nets.minByOrNull { it.second }?.takeIf { it.second <= -10 }?.let { (t, n) ->
                val tv = turnovers[t]!!
                scored(Story("Summer loser", pick(lg, 307, "A rough summer in ${t.school}", "The ${t.name} lost too much", "Where did everybody go?"),
                    "The ${t.name} lost ${tv.departures.take(3).joinToString(", ") { "${it.first.name}" + if (it.first.teamId >= 0) " (to the ${nick(lg.team(it.first.teamId))})" else "" }}" +
                        ", and ${f1(tv.lostPpg)} points a game went with them. We project ${pr(t).w}-${pr(t).l}.",
                    t.id), 4.0 - n / 6.0)
            }
        }
        // The scoring race, by our projected lines.
        run {
            val top3 = lg.teams.flatMap { lg.rosterOf(it) }.sortedByDescending { value(lg, it) }.take(30)
                .map { it to Analysis.project(lg, it) }.sortedByDescending { it.second.ppg }.take(3)
            if (top3.size == 3) scored(Story("Scoring race", pick(lg, 308, "Who wins the scoring title?", "The race for the scoring crown", "Buckets"),
                "Our projections: ${top3.joinToString("; ") { (p, l) -> "${p.name} ${f1(l.ppg)}" }} points a game. " +
                    "${top3[0].first.last} " + (if (top3[0].second.ppg - top3[1].second.ppg >= 2) "has a real cushion." else "leads by a hair, and one hot month changes everything."),
                top3[0].first.teamId, top3[0].first.id), 4.5)
        }

        // A superteam: three of the league's best 25 on one roster.
        val best = lg.teams.flatMap { lg.rosterOf(it) }.sortedByDescending { value(lg, it) }.take(25)
        best.groupBy { it.teamId }.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 3 }?.let { (tid, ps3) ->
            val t = lg.team(tid)
            extra += Story("Superteam", pick(lg, 130, "Three stars, one ball", "The ${t.name} went all in", "Can the ${t.name} share it?"),
                "${ps3.take(3).joinToString(", ") { it.name }}: three of the league's 25 best players, all on the ${t.name}. " +
                    "We project ${pr(t).w}-${pr(t).l} and a title ${often(pr(t).title)}. The question is depth: the rest of the rotation ranks " +
                    "${Previews.ordinal(lg.teams.sortedByDescending { tm -> lg.rosterOf(tm).sortedByDescending { it.ovr }.drop(3).take(5).sumOf { it.ovr } }.indexOf(t) + 1)} in the league.",
                t.id, ps3.first().id)
        }
        // Breakout watch: the Most Improved favorite.
        pv.mip.firstOrNull()?.let { o -> lg.playerOrNull(o.pid)?.let { p ->
            val l = lastLine(lg, p)
            extra += Story("Breakout watch", pick(lg, 140, "${p.name} is about to arrive", "Year ${p.proYears + 1} is the leap year for ${p.name}", "Watch ${p.name}"),
                "${p.name} is ${p.age}" + (l?.let { ", coming off ${f1(it.s.ppg)} points a game" } ?: "") + ", with a ceiling of ${Ratings.shownPro(p.pot)} on our board. " +
                    "He's our Most Improved favorite at ${pct(o.p)}, and the ${lg.team(p.teamId).name} need the jump: ${pr(lg.team(p.teamId)).w} projected wins.",
                p.teamId, p.id)
        } }
        // The defensive anchor.
        pv.dpoy.firstOrNull()?.let { o -> lg.playerOrNull(o.pid)?.let { p ->
            extra += Story("Defense", pick(lg, 150, "${p.name} guards everything", "The league's best defender", "Good luck scoring on ${p.name}"),
                "${p.name} opens as our Defensive Player of the Year pick at ${pct(o.p)}" +
                    (lastLine(lg, p)?.takeIf { it.s.gp > 0 }?.let { " after ${f1(it.s.stl.toDouble() / it.s.gp)} steals and ${f1(it.s.blk.toDouble() / it.s.gp)} blocks a game" } ?: "") + ". " + Takes.nba(lg, pv, lg.team(p.teamId), 1, from = 1),
                p.teamId, p.id)
        } }
        // The rookie race.
        if (pv.roy.size >= 3) {
            val r3 = pv.roy.take(3).mapNotNull { o -> lg.playerOrNull(o.pid)?.let { it to o.p } }
            if (r3.size == 3) extra += Story("Rookie race", pick(lg, 160, "A three-way rookie race", "The class of ${lg.season - 1}", "Who wins Rookie of the Year?"),
                r3.joinToString("; ") { (p, o) -> "${p.name} (${lg.team(p.teamId).name}, ${pct(o)})" } + ". " +
                    if (r3[0].second < 0.25) "Nobody is a clear favorite, so minutes will decide it." else "${r3[0].first.name} starts in front, and the minutes are his.",
                r3[0].first.teamId, r3[0].first.id)
        }
        // A star in a contract year.
        lg.teams.flatMap { lg.rosterOf(it) }.filter { it.contractYears == 1 && it.id != lg.heroId && it.proYears >= 3 }.maxByOrNull { value(lg, it) }
            ?.takeIf { value(lg, it) >= 95 }?.let { p ->
                extra += Story("Contract year", pick(lg, 170, "${p.name} plays for his next deal", "A big year for ${p.name}, in every way", "Contract year: ${p.name}", "${p.name} bets on himself", "Payday is coming for ${p.name}"),
                    "${p.name} is in the last year of his contract. A big season means a max offer next summer, and the ${lg.team(p.teamId).name} " +
                        (if (pr(lg.team(p.teamId)).playoffs >= 0.6) "want to keep him for a playoff run." else "could decide to move him before the deadline."),
                    p.teamId, p.id)
            }
        // A rivalry at the top of a conference.
        for (c in 0..1) {
            val two = ranked.filter { it.confId == c }.take(2)
            if (two.size == 2 && abs(pr(two[0]).w - pr(two[1]).w) <= 3 && pr(two[1]).w >= 50) {
                extra += Story("Conference race", pick(lg, 180 + c, "The ${lg.conf(c).name} comes down to two", "${two[0].name} vs. ${two[1].name}"),
                    "We have the ${two[0].name} at ${pr(two[0]).w} wins and the ${two[1].name} at ${pr(two[1]).w}: the No. 1 seed is a coin flip " +
                        "(${pct(pr(two[0]).top)} to ${pct(pr(two[1]).top)}), and the conference finals probably run through both.",
                    two[0].id)
                break
            }
        }
        val luck = kotlin.random.Random(lg.season * 977L + 5)
        out += extra.sortedByDescending { (scores[it] ?: 5.0) + luck.nextDouble() * 2.5 }.take(4)
        // What the numbers say: luck, breakouts, the hardest road, a contender's hole.
        runCatching { Scout.leagueNotes(lg) }.getOrNull()?.takeIf { it.size >= 3 }?.let { notes ->
            out += Story("By the numbers", pick(lg, 170, "What the numbers say", "Six things the standings won't tell you", "Under the hood"),
                notes.joinToString(" ") { (h, b) -> "$h. $b" })
        }
        // The bottom of the league.
        lg.teams.filter { it.id != u.id }.minByOrNull { pr(it).w }?.let { t ->
            out += Story(
                "Lottery watch",
                pick(lg, 120, "The ${t.name} are playing for the lottery", "A long year ahead for the ${t.name}", "Ping-pong balls and patience", "The ${t.name} are thinking about June"),
                "We have the ${t.name} at ${pr(t).w}-${pr(t).l}, near the bottom of the league" + (if (pr(t).playoffs < 0.01) ", and a playoff spot would be a shock. " else "; they sneak into the playoffs ${often(pr(t).playoffs)}. ") +
                    Takes.nba(lg, pv, t, 1, from = 1),
                t.id,
            )
        }
        return out.take(14)
    }

    /**
     * Last year's issue, graded: our favorite against the real champion, our best call and biggest miss on
     * wins, how far off we were on average, and where last season's MVP started on our board.
     */
    private fun reportCard(lg: League, pv: NbaPreview): Story? {
        val old = lg.proState?.preview?.takeIf { it.season == lg.season - 1 } ?: return null
        val (champ, _) = NbaHistory.finalists(lg, lg.season - 1)
        val fav = old.proj.maxByOrNull { it.value.title }?.let { lg.teams.getOrNull(it.key) } ?: return null
        val err = lg.teams.mapNotNull { t -> old.proj[t.id]?.w?.let { p -> pv.lastWins[t.id]?.takeIf { it >= 0 }?.let { a -> Triple(t, p, a) } } }
        if (err.size < 10) return null
        val avg = err.map { abs(it.second - it.third) }.average()
        val miss = err.maxByOrNull { abs(it.second - it.third) }!!
        // A good call is one that took nerve: a team far from .500, or far from where it had been.
        val call = err.filter { abs(it.third - ProLeague.seasonGames(lg) / 2) >= 10 }.minByOrNull { abs(it.second - it.third) } ?: err.minByOrNull { abs(it.second - it.third) }!!
        val parts = mutableListOf<String>()
        parts += "Last fall we made the ${fav.name} our favorite (${pct(old.proj.getValue(fav.id).title)})." + when {
            champ == null -> ""
            champ.id == fav.id -> " They delivered."
            else -> " The ${champ.name} won it instead, a team we gave ${chance(old.proj[champ.id]?.title ?: 0.0)}."
        }
        parts += "Our biggest miss: the ${miss.first.name}, projected for ${miss.second} wins. They won ${miss.third}."
        if (call.first.id != miss.first.id) parts += "Our best call: the ${call.first.name}, ${call.second} projected and ${call.third} won."
        parts += "On average we missed by ${f1(avg)} wins a team" + when { avg <= 5.5 -> ", a good year for the model."; avg <= 7.5 -> ", about what the best models manage."; else -> ". The league didn't follow the script." }
        NbaHistory.lastMvp(lg)?.let { m ->
            val at = old.mvp.indexOfFirst { lg.playerOrNull(it.pid)?.name == m }
            parts += if (at == 0) "And we had the MVP, $m, at the top of our board." else if (at > 0) "The MVP, $m, started No. ${at + 1} on our board (${pct(old.mvp[at].p)})." else "The MVP, $m, wasn't on our board at all."
        }
        Receipts.paragraph(old.bold, old.graded, old.outcomes, nextYear = true)?.let { parts += it }
        return Story("Report card", pick(lg, 299, "How we did last year", "Grading last year's picks", "What we got right, and wrong"), parts.joinToString(" "),
            (champ ?: fav).id)
    }

    private fun bold(lg: League, pv: NbaPreview): Pair<List<String>, List<Call>> {
        val ps = lg.proState ?: return emptyList<String>() to emptyList()
        val ranked = ranked(lg, pv)
        fun pr(t: Team) = pv.proj.getValue(t.id)
        val pool = mutableListOf<Pair<String, Call>>()
        fun add(text: String, c: Call) { pool += text to c }
        ranked.first().let { if (pr(it).finals < 0.55) add("The ${it.name} don't make the Finals.", Call("NO_FINALS", it.id)) }
        ranked.getOrNull(7)?.let { add("The ${it.name} reach the conference finals.", Call("CONF_FINALS", it.id)) }
        lg.teams.minByOrNull { pr(it).w }?.let { if (pr(it).w <= 26) add("The ${it.name} win fewer than 20 games.", Call("UNDER_W", it.id, n = 20)) }
        pv.roy.firstOrNull()?.let { o -> lg.playerOrNull(o.pid)?.let { add("${it.name} averages 20 points as a rookie.", Call("PPG", pid = it.id, n = 20)) } }
        pv.mip.firstOrNull()?.let { o -> lg.playerOrNull(o.pid)?.let { add("${it.name} wins Most Improved Player.", Call("AWARD", pid = it.id, n = 5)) } }
        if (Eras.of(lg).playIn) add("A team from the play-in wins a first-round series.", Call("PLAYIN_SERIES"))
        ps.history.lastOrNull()?.champion?.takeIf { it >= 0 }?.let { add("The ${lg.team(it).name} lose in the first round.", Call("FIRST_ROUND_EXIT", it)) }
        pv.mvp.getOrNull(3)?.let { o -> lg.playerOrNull(o.pid)?.let { add("${it.name} wins MVP.", Call("AWARD", pid = it.id, n = 1)) } }
        ranked.first().let { if (pr(it).w >= 58) add("The ${it.name} win 65 games.", Call("OVER_W", it.id, n = 65)) }
        lg.teams.filter { pr(it).playoffs in 0.15..0.4 }.maxByOrNull { pr(it).playoffs }?.let { add("The ${it.name} make the playoffs.", Call("PLAYOFFS", it.id)) }
        lg.teams.filter { pr(it).playoffs >= 0.85 && pr(it).title < 0.05 }.minByOrNull { pr(it).playoffs }?.let { add("The ${it.name} miss the playoffs.", Call("MISS_PLAYOFFS", it.id)) }
        pv.roy.getOrNull(2)?.let { o -> lg.playerOrNull(o.pid)?.let { add("${it.name} wins Rookie of the Year.", Call("AWARD", pid = it.id, n = 2)) } }
        pv.dpoy.getOrNull(1)?.let { o -> lg.playerOrNull(o.pid)?.let { add("${it.name} wins Defensive Player of the Year.", Call("AWARD", pid = it.id, n = 3)) } }
        lg.teams.flatMap { lg.rosterOf(it) }.mapNotNull { p -> lastLine(lg, p)?.let { p to it.s.ppg } }.sortedByDescending { it.second }.getOrNull(1)
            ?.let { (p, _) -> add("${p.name} wins the scoring title.", Call("SCORING_TITLE", pid = p.id)) }
        val (hiSeed, loSeed) = if (Eras.of(lg).playIn) 2 to 7 else 1 to 8
        add("A No. $loSeed seed knocks out a No. $hiSeed seed.", Call("SEED_UPSET", n = hiSeed, m = loSeed))
        val picked = pool.distinctBy { it.first }.shuffled(kotlin.random.Random(lg.season * 37L + 3)).take(6)
        val hero = lg.playerOrNull(lg.heroId)?.takeIf { it.teamId >= 0 }
        val own = when {
            hero == null -> null
            hero.proYears == 0 -> "${hero.name} makes the All-Rookie First Team." to Call("HONOR", pid = hero.id, n = 1)
            pv.mvp.take(3).any { it.pid == hero.id } -> "${hero.name} wins MVP." to Call("AWARD", pid = hero.id, n = 1)
            pv.mvp.any { it.pid == hero.id } -> "${hero.name} makes an All-NBA team." to Call("HONOR", pid = hero.id, n = 2)
            else -> "${hero.name} sets a career high in points per game." to
                Call("CAREER_PPG", pid = hero.id, n = (hero.career.filter { it.cls == PRO_YEAR }.maxOfOrNull { it.s.ppg } ?: 0.0).times(10).roundToInt())
        }
        val all = picked + listOfNotNull(own)
        return all.map { it.first } to all.map { it.second }
    }

    /** The editor's letter. */
    fun letter(lg: League, pv: NbaPreview): List<String> {
        val ps = lg.proState
        val ranked = ranked(lg, pv)
        val top = ranked[0]
        val to = pv.proj.getValue(top.id)
        val champ = ps?.history?.lastOrNull()?.champion?.takeIf { it >= 0 }?.let { lg.team(it) }
        val u = lg.user
        val uo = pv.proj.getValue(u.id)
        val out = mutableListOf<String>()
        val (fc, fr) = NbaHistory.finalists(lg, lg.season - 1)
        out += pick(lg, 200, "Welcome to the ${lg.season} season. ", "The ${lg.season} season tips off. ", "Basketball is back. ") +
            (if (fc != null) "Last June the ${fc.name} won it all" + (fr?.let { " over the ${it.name}" } ?: "") + (NbaHistory.lastMvp(lg)?.let { ", and $it was the MVP. " } ?: ". ") else "") +
            "The ${top.name} lead the title race at ${pct(to.title)}. " +
            ((champ ?: fc)?.let { if (it.id == top.id) "The defending champions are the team to catch." else "The defending champion ${it.name} have ${pct(pv.proj.getValue(it.id).title).let { p -> if (p.startsWith("under")) "almost no" else "a $p" }} title chance." } ?: "")
        val summer = PreviewFacts.offseason(lg, ranked)
        val east = lg.teams.filter { it.confId == 0 }.maxByOrNull { pv.proj.getValue(it.id).finals }
        val west = lg.teams.filter { it.confId == 1 }.maxByOrNull { pv.proj.getValue(it.id).finals }
        if (east != null && west != null) out += (summer?.let { "$it " } ?: "") + "Our Finals: the ${east.name} against the ${west.name}. " +
            (pv.mvp.firstOrNull()?.let { lg.playerOrNull(it.pid) }?.let { "${it.name} opens as the MVP favorite." } ?: "")
        if ((east == null || west == null) && summer != null) out[0] = out[0] + " " + summer
        out += (PreviewFacts.lastSeason(lg, u)?.let { "Last season the ${u.name} $it. " } ?: "") + (PreviewFacts.yours(lg, u)?.let { "$it " } ?: "") +
            "We have the ${u.name} at ${uo.w}-${uo.l}, with ${chance(uo.playoffs)} at the playoffs. Turn to the team report for the full breakdown."
        return out
    }
}
