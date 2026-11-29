package com.nh.hoopscoach.game

import java.util.Locale

/**
 * What a season preview has to talk about, beyond the odds: who a player is and how he plays, who the coach
 * is, who left and who arrived, how last season went, what a team does well, and the dates on its schedule.
 * Every line comes from the save, so the copy (and the AI's fact sheet) can tell a team's real story.
 */
object PreviewFacts {
    private fun f1(d: Double) = String.format(Locale.US, "%.1f", d)

    /** "the New York Knicks" / "Duke", for the middle of a sentence. */
    fun name(lg: League, t: Team) = if (lg.pro) "the ${t.name}" else t.school
    fun Name(lg: League, t: Team) = name(lg, t).replaceFirstChar { it.uppercase() }
    /** "the Knicks" / "Duke". */
    fun short(lg: League, t: Team) = if (lg.pro) "the ${t.mascot.ifEmpty { t.name.substringAfterLast(' ') }}" else t.school

    fun position(p: Player) = when (p.pos) { Pos.PG -> "point guard"; Pos.SG -> "shooting guard"; Pos.SF -> "small forward"; Pos.PF -> "power forward"; Pos.C -> "center" }

    fun classWord(p: Player) = when (p.year) { 1 -> "freshman"; 2 -> "sophomore"; 3 -> "junior"; else -> "senior" }

    private fun article(word: String) = if (word.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')) "an" else "a"

    /**
     * What he does on the floor, from his archetype's own description: "a slasher who attacks the rim on offense and
     * jumps the passing lanes on defense", "an elite shooter who stretches the floor from all three levels".
     */
    fun role(p: Player): String {
        if (p.style == Arch.MANUAL) return "a versatile ${position(p)}"
        val label = p.style.label.lowercase().replace("3-and-d", "3-and-D")
        val blurb = p.style.blurb.trim().trimEnd('.')
        val lower = blurb.replaceFirstChar { it.lowercase() }
        val first = blurb.substringBefore(' ')
        val verb = first == "Never" || (first.endsWith("s") && first !in setOf("Floaters", "Fadeaways", "Long"))
        return when {
            verb -> "${article(label)} $label who $lower"
            first == "A" || first == "An" -> lower
            " who " in blurb -> "${article(first)} $lower"
            else -> "${article(label)} $label, $lower"
        }
    }

    /** Where he ranks among everyone in the league, in words (never a raw overall). */
    fun tier(lg: League, p: Player): String {
        val n = lg.players.count { it.teamId >= 0 && it.ovr > p.ovr } + 1
        val pool = if (lg.pro) "the league" else "the country"
        return when {
            n <= 3 -> "one of the three best players in $pool"
            n <= 10 -> "a top-10 player in $pool"
            n <= 25 -> "one of the 25 best players in $pool"
            n <= 60 -> if (lg.pro) "an All-Star-level player" else "an All-America candidate"
            else -> if (lg.pro) "a starter-quality piece" else "a proven college player"
        }
    }

    fun lastLine(lg: League, p: Player): StatLine? =
        p.career.lastOrNull { it.season == lg.season - 1 && it.s.gp > 0 && (!lg.pro || it.cls == PRO_YEAR) }?.s

    fun statLine(s: StatLine): String {
        val parts = mutableListOf("${f1(s.ppg)} points")
        if (s.rpg >= 5) parts += "${f1(s.rpg)} rebounds"
        if (s.apg >= 4) parts += "${f1(s.apg)} assists"
        if (s.gp > 0 && s.blk.toDouble() / s.gp >= 1.8) parts += "${f1(s.blk.toDouble() / s.gp)} blocks"
        return if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }

    /**
     * Who he is, in one clause: "Jalen Brunson, the 29-year-old point guard who averaged 26.0 points and 7.3 assists
     * last season" or "Keegan Burns, a five-star freshman from New Orleans".
     */
    fun sketch(lg: League, p: Player): String {
        val last = lastLine(lg, p)
        val who = if (lg.pro) "the ${p.age}-year-old ${position(p)}" else "a ${classWord(p)} ${position(p)}"
        return when {
            last != null -> "${p.name}, $who who averaged ${statLine(last)} last season"
            !lg.pro && p.year == 1 && p.recruitRank > 0 -> "${p.name}, a ${stars(p.stars)} freshman from ${p.hometown} (No. ${p.recruitRank} in the class)"
            lg.pro && p.proYears == 0 -> "${p.name}, a rookie" + (NbaPreviews.draftPick(lg, p)?.let { " taken No. $it in the draft" } ?: "")
            else -> "${p.name}, $who"
        }
    }

    private fun stars(n: Int) = when (n) { 5 -> "five-star"; 4 -> "four-star"; 3 -> "three-star"; else -> "$n-star" }

    /** The coach, introduced: "Mike Brewer (142-80, one national title)". First mention only. */
    fun coach(lg: League, t: Team): String {
        val c = lg.coachOf(t)
        val name = c.name.takeIf { it.isNotBlank() && it.trim() != "Coach" && !c.name.startsWith("Coach Coach") } ?: "the head coach"
        val bits = mutableListOf<String>()
        if (c.w + c.l > 0) bits += "${c.w} career wins"
        if (c.titles > 0) bits += if (c.titles == 1) "a title on his résumé" else "${c.titles} titles"
        val yearsHere = c.history.count { it.teamId == t.id }
        if (yearsHere == 0) bits += "year one here"
        return if (bits.isEmpty()) name else "$name (${bits.joinToString(", ")})"
    }

    /** Someone who left or arrived, with how and (when we know it) what he did last season. */
    class Move(val name: String, val how: String, val line: StatLine?, val pid: Int = -1, val score: Double = 0.0)

    /** Who left [t] since last season: drafted, graduated, transferred, traded, signed elsewhere or retired. */
    fun departures(lg: League, t: Team): List<Move> {
        val out = mutableListOf<Move>()
        val seen = HashSet<Int>()
        for (p in (lg.players + lg.alumni).distinctBy { it.id }) {
            if (p.teamId == t.id) continue
            val y = p.career.lastOrNull { it.season == lg.season - 1 && it.teamId == t.id && it.s.gp > 0 } ?: continue
            if (lg.pro && y.cls != PRO_YEAR) continue
            val now = lg.teams.getOrNull(p.teamId)
            val how = when {
                now != null && lg.pro -> "now with ${name(lg, now)}"
                now != null -> "transferred to ${now.school}"
                p.left.isNotBlank() -> p.left.substringBefore(" · ").replaceFirstChar { it.lowercase() }.replace(" from ${t.school}", "").replace(" in ${lg.season}", "").replace(" in ${lg.season - 1}", "")
                lg.pro -> "gone"
                else -> "out of eligibility"
            }
            seen += p.id
            out += Move(p.name, how, y.s, p.id, y.s.ppg + y.s.sec / 2000.0)
        }
        // Drafted players who left no record of their own.
        if (!lg.pro) for (d in lg.draftHistory) {
            if (d.teamId != t.id || d.season < lg.season - 1 || (d.pid >= 0 && d.pid in seen)) continue
            if (out.any { it.name == d.playerName }) continue
            out += Move(d.playerName, "drafted No. ${d.pick}${if (d.nba.isNotBlank()) " by ${d.nba}" else ""}", null, d.pid, 20.0 - d.pick / 5.0)
        }
        return out.sortedByDescending { it.score }
    }

    /** Who's new at [t]: recruits, transfers, trades, free agents and rookies. */
    fun arrivals(lg: League, t: Team): List<Move> = lg.rosterOf(t).mapNotNull { p ->
        val prev = p.career.lastOrNull { it.season == lg.season - 1 }
        val from = prev?.teamId?.takeIf { it >= 0 && it != t.id }?.let { lg.teams.getOrNull(it) }
        when {
            !lg.pro && p.year == 1 && p.recruitRank in 1..120 -> Move(p.name, "the No. ${p.recruitRank} recruit in the class, a ${stars(p.stars)} ${position(p)} from ${p.hometown}", null, p.id, 40.0 / kotlin.math.sqrt(p.recruitRank.toDouble()))
            lg.pro && p.proYears == 0 -> NbaPreviews.draftPick(lg, p)?.let { Move(p.name, "the No. $it pick in the draft", null, p.id, 30.0 / kotlin.math.sqrt(it.toDouble())) }
            from != null -> Move(p.name, if (lg.pro) "over from ${name(lg, from)}" else "a transfer from ${from.school}", prev.s.takeIf { it.gp > 0 }, p.id, prev.s.ppg + 2)
            else -> null
        }
    }.sortedByDescending { it.score }

    fun moveLine(m: Move): String = m.name + ", " + m.how + (m.line?.let { " (${statLine(it)} last season)" } ?: "")

    /** How last season ended: "went 24-9 and reached the Sweet 16". */
    fun lastSeason(lg: League, t: Team): String? {
        val h = t.history.lastOrNull()?.takeIf { it.season == lg.season - 1 } ?: return null
        val how = if (lg.pro) when {
            h.result == "Champion" -> "won the championship"
            h.result.startsWith("Lost in the ") -> "lost in the ${h.result.removePrefix("Lost in the ")}"
            h.result == "Missed playoffs" -> "missed the playoffs"
            h.result.isBlank() -> "finished the season"
            else -> "reached the ${h.result}"
        } else Previews.lastSeason(h.result)
        return "went ${h.w}-${h.l} and $how"
    }

    /** Who they are on the floor: the game plan and the two things they do best. */
    fun identity(lg: League, t: Team): String {
        val off = when (t.plan.offense) {
            Offense.UPTEMPO -> "play fast and run at every chance"
            Offense.GRIND -> "slow it down and grind out possessions"
            Offense.INSIDE -> "pound the ball inside"
            Offense.PERIMETER -> "spread the floor and fire away from deep"
            else -> "play a balanced, read-the-defense offense"
        }
        val def = when (t.plan.defense) {
            Defense.ZONE -> "sit in a 2-3 zone"
            Defense.PRESS -> "press full court"
            Defense.PACKLINE -> "pack the paint on defense"
            else -> "guard man-to-man"
        }
        val strengths = Previews.profile(lg, t).sortedByDescending { it.second }.take(2).map { it.first.lowercase() }
        return "${Name(lg, t)} ${if (lg.pro) "like" else "likes"} to $off and $def, and the roster's best traits are ${strengths.joinToString(" and ")}."
    }

    /** "game 12, at Louisville" / "game 3 at home against the Celtics". */
    fun gameWhen(lg: League, t: Team, g: Game): String {
        val n = lg.games.count { it.involves(t.id) && it.day <= g.day && it.type != GameType.PLAYOFF }
        val opp = lg.team(g.opp(t.id))
        return "game $n, " + when {
            g.neutral -> "against ${name(lg, opp)} on a neutral floor"
            g.home == t.id -> "at home against ${name(lg, opp)}"
            else -> "at ${if (lg.pro) opp.name.substringBeforeLast(' ') else opp.school}"
        }
    }

    /** The game to circle on [t]'s schedule: a rivalry first, then the strongest opponent. */
    fun circle(lg: League, t: Team): Game? {
        val left = lg.games.filter { !it.played && it.involves(t.id) && (it.type == GameType.CONF || it.type == GameType.NONCONF || it.type == GameType.EVENT) }
        return left.filter { lg.rivalry(it) != null }.minByOrNull { it.day }
            ?: left.maxByOrNull { lg.team(it.opp(t.id)).elo }
    }

    /** The opener, in a sentence. */
    fun opener(lg: League, t: Team): String? = lg.games.filter { it.involves(t.id) && it.type != GameType.PLAYOFF }.minByOrNull { it.day }?.let { g ->
        val opp = lg.team(g.opp(t.id))
        "It opens ${if (g.home == t.id) "at home against" else "on the road at"} ${name(lg, opp)}" + (lg.rivalry(g)?.let { ", a rivalry game from the first night" } ?: "") + "."
    }

    /** A rivalry's series in words, without "0 of these" when the dynasty hasn't kept score yet. */
    fun series(lg: League, r: Rivalry, home: Team, away: Team): String {
        val h = r.winsFor(home.id); val a = r.winsFor(away.id)
        return when {
            h + a == 0 -> "It's the first meeting of this dynasty, so the old grudges are all anyone has to go on."
            h == a -> "The series is dead even at $h-$a."
            else -> {
                val lead = if (h > a) home else away
                "${Name(lg, lead)} ${if (lg.pro) "lead" else "leads"} the series ${maxOf(h, a)}-${minOf(h, a)}" +
                    (if (r.streak >= 2 && r.streakTeam == lead.id) " and ${if (lg.pro) "have" else "has"} won ${r.streak} straight." else ".")
            }
        }
    }

    /**
     * The offseason in a paragraph: the biggest arrivals in the league (where they landed and what they did before),
     * and the biggest losses on the best teams. Null when nothing moved (a brand-new league).
     */
    fun offseason(lg: League, top: List<Team>): String? {
        val moves = lg.teams.flatMap { t -> arrivals(lg, t).take(2).map { t to it } }.sortedByDescending { it.second.score }.take(3)
        val losses = top.take(8).flatMap { t -> departures(lg, t).take(1).map { t to it } }.sortedByDescending { it.second.score }.take(2)
        if (moves.isEmpty() && losses.isEmpty()) return null
        val parts = mutableListOf<String>()
        if (moves.isNotEmpty()) parts += "The summer's biggest moves: " + moves.joinToString("; ") { (t, m) -> "${m.name} to ${short(lg, t)}, ${m.how}" + (m.line?.let { l -> " (${statLine(l)} last season)" } ?: "") } + "."
        if (losses.isNotEmpty()) parts += losses.joinToString(" ") { (t, m) -> "${Name(lg, t)} lost ${m.name}, ${m.how}." }
        return parts.joinToString(" ")
    }

    /** Your own team's offseason, in a sentence or two. */
    fun yours(lg: League, t: Team): String? {
        val g = departures(lg, t).firstOrNull(); val a = arrivals(lg, t).firstOrNull()
        if (g == null && a == null) return null
        return listOfNotNull(g?.let { "You lost ${moveLine(it)}." }, a?.let { "You added ${moveLine(it)}." }).joinToString(" ")
    }

    /** One paragraph of plain facts for the AI's fact sheet: everything a writer would want on [t]. */
    fun brief(lg: League, t: Team): String = buildString {
        append("${Name(lg, t)}. ")
        append("Head coach: ${coach(lg, t)}. ")
        lastSeason(lg, t)?.let { append("Last season it $it. ") }
        lg.rosterOf(t).sortedByDescending { it.ovr }.take(3).forEach { append("Key player: ${sketch(lg, it)}; ${role(it)}. ") }
        departures(lg, t).take(3).takeIf { it.isNotEmpty() }?.let { append("Gone: ${it.joinToString("; ") { m -> moveLine(m) }}. ") }
        arrivals(lg, t).take(3).takeIf { it.isNotEmpty() }?.let { append("New: ${it.joinToString("; ") { m -> moveLine(m) }}. ") }
        append(identity(lg, t)).append(' ')
        circle(lg, t)?.let { g -> append("Game to circle: ${gameWhen(lg, t, g)}${lg.rivalry(g)?.let { r -> " (${NbaRivalries.title(lg, r)})" } ?: ""}. ") }
        lg.rosterOf(t).filter { it.out }.maxByOrNull { it.ovr }?.let { append("Injured: ${it.name}, ${it.injury.ifBlank { "out" }}. ") }
    }.trim()
}
