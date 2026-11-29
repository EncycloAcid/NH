package com.nh.hoopscoach.game

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Writes the preview's storylines from their verified topics (see [PreviewTopics]): a kicker, a
 * headline and a body in the voice of a sports weekly. Every kind of story has many headlines and
 * sentence choices, and an issue never uses the same headline pattern twice, so two title contenders
 * on the same cover don't read the same.
 */
object StoryDesk {
    private class Pen(seed: Long) {
        val r = kotlin.random.Random(seed)
        val usedHeads = mutableSetOf<String>()
        fun one(vararg o: String) = o[r.nextInt(o.size)]
        /** A headline pattern this issue hasn't used yet (by its template, not its filled text). */
        fun head(kind: String, options: List<String>, fill: (String) -> String): String {
            val fresh = options.filterNot { "$kind|$it" in usedHeads }.ifEmpty { options }
            val pick = fresh[r.nextInt(fresh.size)]
            usedHeads += "$kind|$pick"
            return fill(pick)
        }
    }

    private fun pct(p: Double) = "${(p * 100).roundToInt()}%"
    private fun f1(d: Double) = String.format(Locale.US, "%.1f", d)
    private fun nick(lg: League, t: Team) = if (lg.pro) t.name.substringAfterLast(' ') else t.mascot
    private fun name(lg: League, t: Team) = if (lg.pro) "the ${t.name}" else t.school
    private fun Name(lg: League, t: Team) = name(lg, t).replaceFirstChar { it.uppercase() }
    private fun cls(p: Player) = when (p.cls.uppercase()) { "FR" -> "freshman"; "SO" -> "sophomore"; "JR" -> "junior"; "SR" -> "senior"; else -> p.cls.lowercase() }
    private fun line(s: StatLine) = "${f1(s.ppg)} points" + (if (s.rpg >= 4) ", ${f1(s.rpg)} rebounds" else "") + (if (s.apg >= 3) " and ${f1(s.apg)} assists" else "")

    /** The issue being written (it isn't on the league yet while it's built). */
    private var college: Preview? = null
    private var pro: NbaPreview? = null

    fun write(lg: League, topics: List<PreviewTopic>, college: Preview? = null, pro: NbaPreview? = null): List<Story> {
        val pen = Pen(lg.season * 104_729L + lg.userTeamId)
        this.college = college ?: lg.preview?.takeIf { it.season == lg.season }
        this.pro = pro ?: lg.proState?.preview?.takeIf { it.season == lg.season }
        return try { topics.mapNotNull { tp -> runCatching { story(lg, pen, tp) }.getOrNull() } } finally { this.college = null; this.pro = null }
    }

    private fun titleOdds(lg: League, id: Int): Pair<Double, String> =
        if (lg.pro) (pro?.proj?.get(id)?.let { it.title to "${it.w}-${it.l}" } ?: (0.0 to ""))
        else (college?.odds?.get(id)?.title ?: 0.0) to (college?.proj?.get(id)?.let { "${it.w}-${it.l}" } ?: "")

    private fun story(lg: League, pen: Pen, tp: PreviewTopic): Story? {
        val t = lg.teams.getOrNull(tp.teamId) ?: return null
        val N = name(lg, t); val Nc = Name(lg, t); val nk = nick(lg, t)
        val roster = lg.rosterOf(t).sortedByDescending { it.ovr }
        val star = roster.firstOrNull()
        val second = roster.getOrNull(1)
        val coach = lg.coachOf(t)
        val coachIntro = PreviewFacts.coach(lg, t)
        val conf = lg.conf(t.confId).name.let { if (lg.pro) "the $it" else it }
        val pronoun = if (lg.pro) "they" else "it"
        // "the New York Knicks" inside a headline, "The New York Knicks" when it opens one.
        val headName = if (lg.pro) "the ${t.name}" else t.school
        fun fillRaw(s: String, extra: Map<String, String>) = (mapOf("team" to headName, "nick" to nk, "school" to t.school, "star" to (star?.name ?: nk), "starlast" to (star?.last ?: nk),
            "coach" to coach.name, "coachlast" to coach.last, "conf" to conf) + extra).entries.fold(s) { acc, (k, v) -> acc.replace("{$k}", v) }
        fun fill(s: String, extra: Map<String, String> = emptyMap()) = fillRaw(s, extra).replaceFirstChar { it.uppercase() }
        fun para(vararg parts: String?) = parts.filterNot { it.isNullOrBlank() }.joinToString(" ")
        val last = PreviewFacts.lastSeason(lg, t)
        val gone = PreviewFacts.departures(lg, t)
        val new = PreviewFacts.arrivals(lg, t)
        return when (tp.kind) {
            "title" -> {
                val p = Regex("(\\d+)% title chance").find(tp.facts)?.groupValues?.get(1)?.toDoubleOrNull()?.div(100) ?: titleOdds(lg, t.id).first
                val rec = Regex("projected (\\d+-\\d+)").find(tp.facts)?.groupValues?.get(1) ?: titleOdds(lg, t.id).second
                val head = pen.head("title", listOf(
                    "{team}: the title case", "Why {team} can win it all", "{team} and the weight of expectation", "The case for {team}",
                    "{nick} built for April", "Is this {team}'s year?", "{team} have everything but the trophy", "Everybody's chasing {team}",
                    "{starlast} and {team} take aim at the title", "The favorite's burden: {team}", "{team}: all in", "What could stop {team}?",
                )) { fill(it) }
                val kicker = pen.one("The favorite", "Title watch", "Contender", "The front-runner", "Championship or bust")
                val body = listOf(
                    para(
                        last?.let { "Last season $N $it." } ?: "",
                        star?.let { s -> "This year it starts with ${PreviewFacts.sketch(lg, s)}: ${PreviewFacts.role(s)}, and ${PreviewFacts.tier(lg, s)}." },
                        second?.let { "${it.name} is the second option most contenders would build around, ${PreviewFacts.role(it)}." },
                    ),
                    para(
                        new.firstOrNull()?.let { "The addition that could tip it: ${PreviewFacts.moveLine(it)}." },
                        gone.firstOrNull()?.let { "What they have to replace: ${PreviewFacts.moveLine(it)}." },
                        PreviewFacts.identity(lg, t),
                    ),
                    para(
                        "$coachIntro has the deepest roster ${if (lg.pro) "in the league" else "he's had"}, and the pressure that comes with it.",
                        pen.one("We give $N a ${pct(p)} title chance and a projected $rec record, the kind of number that sounds small until you look at the rest of the field.",
                            "$Nc won it all in ${pct(p)} of our simulated seasons, with the average year ending $rec.",
                            "Our simulations: $rec, and a title ${pct(p)} of the time. Nobody does better."),
                    ),
                ).filter { it.isNotBlank() }
                Story(kicker, head, body.joinToString("\n\n"), t.id, star?.id ?: -1)
            }
            "turnover" -> {
                val head = pen.head("turnover", listOf(
                    "{team}: rebuilding the rotation", "A whole new {team}", "Meet the new {nick}", "{team} start over on the fly", "Who are these {nick}?",
                    "Spare parts and big hopes at {school}", "{coachlast}'s reload", "New faces, same expectations for {team}", "{team} turn the page",
                )) { fill(it) }
                Story(pen.one("New look", "Reload", "Roster turnover", "Starting fresh"), head, listOf(
                    para(last?.let { "$Nc $it a year ago." }, tp.facts.substringBefore(" Newcomers").let { "$it." }.replace("..", ".")),
                    gone.take(3).takeIf { it.isNotEmpty() }?.let { "Gone: " + it.joinToString("; ") { m -> PreviewFacts.moveLine(m) } + "." } ?: "",
                    new.take(3).takeIf { it.isNotEmpty() }?.let { "In their place: " + it.joinToString("; ") { m -> PreviewFacts.moveLine(m) } + "." } ?: "",
                    para("It's on $coachIntro to make it fit.", pen.one("If the new pieces click by ${if (lg.pro) "the All-Star break" else "conference play"}, $N could be dangerous.", "The first month will be messy. The measuring stick comes later.", "It might take a while. It might not. That's what makes $N interesting.")),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id)
            }
            "departures" -> {
                val top = gone.take(3).takeIf { it.isNotEmpty() } ?: return null
                val head = pen.head("departures", listOf("Life after {gone} at {school}", "{team} said goodbye to {gone}", "Replacing {gone}", "Who's gone at {school}", "{team} and the hole {gonelast} left")) {
                    fill(it, mapOf("gone" to top[0].name, "gonelast" to top[0].name.substringAfterLast(' ')))
                }
                Story(pen.one("Who's gone", "Departures", "The exodus", "Moving on"), head, listOf(
                    last?.let { "$Nc $it, and then the roster scattered." } ?: "",
                    top.joinToString(" ") { m -> "${m.name}: ${m.how}" + (m.line?.let { l -> ", after ${PreviewFacts.statLine(l)} a game" } ?: "") + "." },
                    para(
                        star?.let { "What's left starts with ${PreviewFacts.sketch(lg, it)}, ${PreviewFacts.role(it)}." },
                        new.firstOrNull()?.let { "The biggest new piece is ${PreviewFacts.moveLine(it)}." },
                        "We still have $N ${projWords(lg, t)}.",
                    ),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id)
            }
            "arrivals" -> {
                val top = new.take(3).takeIf { it.isNotEmpty() } ?: return null
                val lead = lg.playerOrNull(top[0].pid)
                val head = pen.head("arrivals", listOf("Meet the new faces at {school}", "{newcomer} and the new {nick}", "{team} went shopping", "Reinforcements at {school}", "Fresh blood for {team}")) {
                    fill(it, mapOf("newcomer" to top[0].name))
                }
                Story(pen.one("New faces", "Arrivals", "Reinforcements", "The newcomers"), head, listOf(
                    para(last?.let { "$Nc $it, and decided that wasn't good enough." } ?: "$Nc reloaded."),
                    para(top.joinToString(" ") { m -> PreviewFacts.moveLine(m).replaceFirstChar { it.uppercase() } + "." }),
                    para(lead?.let { "Watch ${it.last} first: ${PreviewFacts.role(it)}." }, star?.takeIf { it.id != lead?.id }?.let { "He joins ${it.name}, ${PreviewFacts.tier(lg, it)}." }, "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id, lead?.id ?: -1)
            }
            "comeback" -> {
                val p = lg.playerOrNull(tp.pid) ?: return null
                val head = pen.head("comeback", listOf("{player} is back", "The return of {player}", "{player}'s second act", "Healthy again: {player}")) { fill(it, mapOf("player" to p.name)) }
                Story(pen.one("The comeback", "Back in action", "Return"), head, listOf(
                    para(tp.facts),
                    para("Healthy, he's ${PreviewFacts.role(p)}, and ${PreviewFacts.tier(lg, p)}.", "$Nc missed him more than the standings admitted."),
                    para("If his ${p.lastPart.ifBlank { "body" }.lowercase()} holds up, $N ${if (lg.pro) "get" else "gets"} back a piece nobody accounted for in the summer.", "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id, p.id)
            }
            "lastdance" -> {
                val p = lg.playerOrNull(tp.pid) ?: return null
                val head = pen.head("lastdance", listOf("{player}'s last run", "One more year for {player}", "Last dance at {school}", "{player} and the clock")) { fill(it, mapOf("player" to p.name)) }
                Story(pen.one("Last dance", "Final season", "One more"), head, listOf(
                    "This is the last ${if (lg.pro) "run" else "college season"} for ${PreviewFacts.sketch(lg, p)}." + (if (lg.pro) " ${tp.facts}" else ""),
                    para("He's ${PreviewFacts.role(p)}, and $N will go as far as he can carry it.", last?.let { "A year ago they $it." }),
                    para("There's no next year to wait for. That tends to sharpen a player.", "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id, p.id)
            }
            "injury" -> {
                val p = lg.playerOrNull(tp.pid) ?: return null
                val head = pen.head("injury", listOf(
                    "{team}: covering {player}'s absence", "Life without {player}", "{team} wait on {player}", "The hole {player} leaves", "Next man up at {school}",
                    "{team}'s first test: no {playerlast}", "How {team} survive without {playerlast}",
                )) { fill(it, mapOf("player" to p.name, "playerlast" to p.last)) }
                val next = roster.firstOrNull { it.id != p.id && it.pos == p.pos } ?: roster.firstOrNull { it.id != p.id }
                Story(pen.one("Injury report", "Next man up", "Medical watch", "Absence"), head, listOf(
                    para(tp.facts, "That takes ${PreviewFacts.sketch(lg, p)}, out of the lineup: ${PreviewFacts.role(p)}."),
                    next?.let { para("The minutes go to ${PreviewFacts.sketch(lg, it)}.", "He's ${PreviewFacts.role(it)}, a different player, so $N will look different too.") } ?: "",
                    para(pen.one("If $N can tread water until ${p.last} is back, the ceiling hasn't changed.", "The question isn't whether $N misses him. It's how much.", "Every win without him is a bonus."), "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id, p.id)
            }
            "coach" -> {
                val prev = coach.history.lastOrNull()
                val head = pen.head("coach", listOf(
                    "{team}: a new voice on the bench", "{coachlast} takes over {team}", "The {coachlast} era begins", "{team} hand it to {coachlast}",
                    "A fresh start under {coachlast}", "{coachlast}'s first test", "New coach, new rules at {school}", "{team} turn to {coachlast}",
                )) { fill(it) }
                Story(pen.one("New coach", "Coaching change", "Sideline shift", "First year"), head, listOf(
                    para(prev?.let { "${coach.name} arrives from ${it.team}, where he went ${it.w}-${it.l} last season." } ?: "${coach.name} takes over.",
                        "He's ${coach.w}-${coach.l} for his career" + (if (coach.titles > 0) ", with ${if (coach.titles == 1) "a title" else "${coach.titles} titles"}." else "."),
                        last?.let { "He inherits a team that $it." }),
                    para(star?.let { "His first job is building around ${PreviewFacts.sketch(lg, it)}." }, PreviewFacts.identity(lg, t)),
                    para(pen.one("First-year coaches usually get a grace period. ${coach.last} might not need one.", "The players are still learning his system. So are the fans.", "Year one is for installing habits. The wins can come later."), "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id)
            }
            "production" -> {
                val p = lg.playerOrNull(tp.pid) ?: return null
                val head = pen.head("production", listOf(
                    "{player}: proven production", "{player} picks up where he left off", "Nobody scores like {player}", "The {playerlast} problem",
                    "Can anyone guard {player}?", "{player} wants more", "Bucket-getter: {player}", "{player} and the encore",
                )) { fill(it, mapOf("player" to p.name, "playerlast" to p.last)) }
                val mate = roster.firstOrNull { it.id != p.id }
                Story(pen.one("Star watch", "The scorer", "Production", "Must-see"), head, listOf(
                    para(PreviewFacts.sketch(lg, p) + ".", "He's ${PreviewFacts.role(p)}, and ${PreviewFacts.tier(lg, p)}."),
                    para(last?.let { "His team $it." }, mate?.let { "This year he has ${PreviewFacts.sketch(lg, it)} beside him." }, PreviewFacts.identity(lg, t)),
                    para(pen.one("Defenses know he's coming. They still haven't figured out how to stop him.", "He'll see every gimmick defense in the book this season.", "Repeating it is the hard part; the scouting reports all start with his name now."),
                        "We have $N ${projWords(lg, t)}."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id, p.id)
            }
            "rivalry" -> {
                val g = lg.games.firstOrNull { !it.played && lg.rivalry(it) != null && it.home == t.id } ?: return null
                val rv = lg.rivalry(g) ?: return null
                val home = lg.team(g.home); val away = lg.team(g.away)
                val title = NbaRivalries.title(lg, rv)
                val head = pen.head("rivalry", listOf(
                    "{home} and {away}: a date to circle", "Circle {when}: {away} at {home}", "{rivalry}: the renewal", "Bad blood: {away} vs. {home}",
                    "The {rivalry} is back", "Mark your calendar: {away} at {home}",
                )) { fill(it, mapOf("home" to PreviewFacts.short(lg, home).removePrefix("the "), "away" to PreviewFacts.short(lg, away).removePrefix("the "),
                    "when" to PreviewFacts.gameWhen(lg, home, g).substringBefore(','), "rivalry" to title)) }
                val hs = lg.rosterOf(home).maxByOrNull { it.ovr }; val asx = lg.rosterOf(away).maxByOrNull { it.ovr }
                Story(pen.one("Rivalry", "Circle it", "Bad blood", "Grudge match"), head, listOf(
                    para("${if (title.contains("Rivalry") || title.startsWith("Battle")) "The $title" else title} comes to ${if (lg.pro) home.name.substringBeforeLast(' ') else home.school} in ${PreviewFacts.gameWhen(lg, home, g).substringBefore(',')} of ${PreviewFacts.name(lg, home).let { if (it.endsWith("s")) "$it'" else "$it's" }} season.",
                        PreviewFacts.series(lg, rv, home, away), RivalryHeat.of(lg, rv).takeIf { it >= 3 }?.let { "It runs ${RivalryHeat.label(it).lowercase()} right now." }),
                    para(hs?.let { "The home side leans on ${PreviewFacts.sketch(lg, it)}." }, asx?.let { "The visitors answer with ${PreviewFacts.sketch(lg, it)}." }),
                    pen.one("Throw out the records. Nobody does in this one.", "One of these fan bases will be unbearable for a year.", "It's the game both sides check for first when the schedule comes out."),
                ).filter { it.isNotBlank() }.joinToString("\n\n"), t.id)
            }
            else -> null
        }
    }

    /** "projected 24-7" in words, with the playoff or NCAA odds. */
    private fun projWords(lg: League, t: Team): String =
        if (lg.pro) pro?.proj?.get(t.id)?.let { "at ${it.w}-${it.l}, a playoff team ${NbaPreviews.often(it.playoffs)}" } ?: "in the mix"
        else college?.proj?.get(t.id)?.let { p -> "at ${p.w}-${p.l}" + (college?.odds?.get(t.id)?.let { ", in the NCAA Tournament ${NbaPreviews.often(it.ncaa)}" } ?: "") } ?: "in the mix"
}
