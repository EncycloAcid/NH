package com.nh.hoopscoach.game

import java.util.Locale

data class PreviewTopic(val kind: String, val teamId: Int, val pid: Int = -1, val subject: String, val facts: String, val priority: Double)

object PreviewTopics {
    fun select(lg: League, college: Preview? = lg.preview, pro: NbaPreview? = lg.proState?.preview): List<PreviewTopic> {
        val out = mutableListOf<PreviewTopic>()
        val title = if (lg.pro) pro?.proj?.mapValues { it.value.title }.orEmpty() else college?.odds?.mapValues { it.value.title }.orEmpty()
        title.entries.sortedWith(compareByDescending<Map.Entry<Int, Double>> { it.value }.thenBy { it.key }).take(2).forEach { (id, p) ->
            val t = lg.teams.firstOrNull { it.id == id } ?: return@forEach
            val record = if (lg.pro) pro?.proj?.get(id)?.let { "${it.w}-${it.l}" } else college?.proj?.get(id)?.let { "${it.w}-${it.l}" }
            out += PreviewTopic("title", id, subject = "${t.name}: the title case", facts = "${PreviewWriting.percent(p)} title chance; projected $record.", priority = 4.0 + p)
        }
        val production = (lg.players + lg.alumni).distinctBy { it.id }.flatMap { p -> p.career.filter {
            it.season == lg.season - 1 && (!lg.pro || it.cls == PRO_YEAR)
        }.map { Triple(it.teamId, p.id, it.s) } }.groupBy { it.first }
        lg.teams.forEach { t ->
            val roster = lg.rosterOf(t)
            val prior = production[t.id].orEmpty()
            val minutes = prior.sumOf { it.third.sec }
            if (minutes > 0) {
                val retained = prior.filter { it.second in t.roster }.sumOf { it.third.sec }.toDouble() / minutes
                if (retained < 0.65) out += PreviewTopic("turnover", t.id, subject = "${t.name}: rebuilding the rotation",
                    facts = "Returns ${PreviewWriting.percent(retained)} of last season's minutes. Newcomers: " + roster.filter { p ->
                        p.career.lastOrNull { it.season == lg.season - 1 }?.teamId != t.id
                    }.sortedByDescending { it.ovr }.take(2).joinToString { p -> p.name + if (p.recruitRank > 0 && p.year == 1) " (recruit No. ${p.recruitRank})" else " (${p.posLabel})" }, priority = 2.0 + 2 * (1 - retained))
            }
            roster.filter { it.out }.maxByOrNull { it.ovr }?.let { p ->
                out += PreviewTopic("injury", t.id, p.id, "${t.name}: covering ${p.name}'s absence",
                    "${p.name} is out ${if (p.injGames >= Injuries.SEASON_OUT) "for the season" else "for ${p.injGames} team games"} with ${p.injury.ifBlank { "an injury" }}.", 4.5 + p.ovr / 100.0)
            }
            val c = lg.coachOf(t)
            if (c.history.lastOrNull()?.let { it.teamId != t.id } == true) out += PreviewTopic("coach", t.id,
                subject = "${t.name}: a new voice on the bench", facts = "${c.name} coached ${c.history.last().team} last season; current job security ${c.security}/100.", priority = 3.4)
        }
        lg.players.filter { it.teamId >= 0 }.mapNotNull { p ->
            p.career.lastOrNull { it.season == lg.season - 1 && it.s.gp > 0 && (!lg.pro || it.cls == PRO_YEAR) }?.let { p to it.s }
        }.sortedByDescending { it.second.ppg }.take(2).forEach { (p, s) ->
            out += PreviewTopic("production", p.teamId, p.id, "${p.name}: proven production",
                String.format(Locale.US, "Last season: %.1f PPG, %.1f RPG, %.1f APG in %d appearances.", s.ppg, s.rpg, s.apg, s.gp), 3.0 + s.ppg / 30)
        }
        lg.games.filter { !it.played && lg.rivalry(it) != null }.sortedWith(compareByDescending<Game> { it.involves(lg.userTeamId) }.thenBy { it.day }).firstOrNull()?.let { g ->
            out += PreviewTopic("rivalry", g.home, subject = "${lg.team(g.home).school} and ${lg.team(g.away).school}: a date to circle",
                facts = "On day ${g.day}, ${lg.team(g.away).name} and ${lg.team(g.home).name} meet ${if (g.neutral) "at a neutral site" else "on ${lg.team(g.home).school}'s floor"} ${lg.rivalry(g)!!.name.takeIf { it.isNotBlank() }?.let { "in the $it" } ?: "in their rivalry game"}.", priority = 3.6)
        }
        // Who left and who arrived: the biggest offseason stories on the teams that matter most.
        val ranked = title.entries.sortedByDescending { it.value }.map { it.key }
        val watch = (listOf(lg.userTeamId) + ranked.take(12)).distinct().mapNotNull { id -> lg.teams.getOrNull(id) }
        watch.mapNotNull { t -> PreviewFacts.departures(lg, t).takeIf { it.isNotEmpty() }?.let { t to it } }
            .maxByOrNull { (_, g) -> g.take(3).sumOf { it.score } }?.let { (t, g) ->
                out += PreviewTopic("departures", t.id, subject = "${t.name}: who's gone", facts = g.take(3).joinToString("; ") { PreviewFacts.moveLine(it) },
                    priority = 3.2 + g.take(3).sumOf { it.score } / 40 + (if (t.id == lg.userTeamId) 0.6 else 0.0))
            }
        watch.mapNotNull { t -> PreviewFacts.arrivals(lg, t).takeIf { it.isNotEmpty() }?.let { t to it } }
            .maxByOrNull { (_, a) -> a.take(3).sumOf { it.score } }?.let { (t, a) ->
                out += PreviewTopic("arrivals", t.id, a.first().pid, "${t.name}: new faces", a.take(3).joinToString("; ") { PreviewFacts.moveLine(it) },
                    3.0 + a.take(3).sumOf { it.score } / 40 + (if (t.id == lg.userTeamId) 0.6 else 0.0))
            }
        // Back from an injury that cost him much of last season.
        lg.players.filter { p -> p.teamId >= 0 && !p.out && p.injCount > 0 && p.ovr >= 72 }.mapNotNull { p ->
            val y = p.career.lastOrNull { it.season == lg.season - 1 && (!lg.pro || it.cls == PRO_YEAR) } ?: return@mapNotNull null
            val team = lg.teams.getOrNull(y.teamId)?.history?.lastOrNull { it.season == lg.season - 1 }?.let { it.w + it.l } ?: return@mapNotNull null
            if (team <= 0 || y.s.gp > team * 0.55) null else Triple(p, y.s.gp, team)
        }.maxByOrNull { it.first.ovr }?.let { (p, gp, games) ->
            out += PreviewTopic("comeback", p.teamId, p.id, "${p.name}: the comeback",
                "${p.name} played only $gp of ${games} games last season${p.lastPart.takeIf { it.isNotBlank() }?.let { " after a ${it.lowercase()} injury" } ?: " because of injury"}.", 3.3 + p.ovr / 100.0)
        }
        // A senior's last college season, or a veteran's last run.
        lg.players.filter { p -> p.teamId >= 0 && p.ovr >= 76 && if (lg.pro) p.age >= 35 else p.year >= 4 }
            .maxByOrNull { it.ovr }?.let { p ->
                out += PreviewTopic("lastdance", p.teamId, p.id, "${p.name}: the last dance",
                    if (lg.pro) "${p.name} is ${p.age}, with ${p.proYears} seasons behind him." else "${p.name} is a senior: this is his last college season.", 2.9 + p.ovr / 100.0)
            }
        return out.sortedWith(compareByDescending<PreviewTopic> { it.priority }.thenBy { it.teamId }.thenBy { it.kind })
            .distinctBy { it.kind to it.teamId }.let { all ->
                val kinds = mutableSetOf<String>()
                (all.filter { kinds.add(it.kind) } + all).distinct().take(8)
            }
    }

    /** The issue's storylines, written for their kind of story (see [StoryDesk]). */
    fun stories(lg: League, topics: List<PreviewTopic>, college: Preview? = null, pro: NbaPreview? = null) = StoryDesk.write(lg, topics, college, pro)

    /**
     * Gives each story its own topic: the one whose subject it names (the longest name first, so "North Carolina and
     * NC State" beats "North Carolina Tar Heels"), else its player, else its team; never a topic already taken. A school
     * with two topics (its title odds and a rivalry date) no longer has both stories credited to the first.
     */
    fun assign(lg: League, topics: List<PreviewTopic>, texts: List<String>): List<PreviewTopic?> {
        val used = mutableSetOf<PreviewTopic>()
        fun name(t: PreviewTopic) = t.subject.substringBefore(':').trim()
        return texts.map { text ->
            fun free(c: List<PreviewTopic>) = c.firstOrNull { it !in used }
            val bySubject = topics.filter { name(it).isNotEmpty() && text.contains(name(it), true) }.sortedByDescending { name(it).length }
            val byPlayer = topics.filter { t -> t.pid >= 0 && lg.playerOrNull(t.pid)?.let { text.contains(it.name, true) } == true }
            val byTeam = topics.filter { t -> lg.teams.firstOrNull { it.id == t.teamId }?.let { text.contains(it.school, true) } == true }
            (free(byPlayer.filter { it in bySubject }) ?: free(bySubject) ?: free(byPlayer) ?: free(byTeam))?.also { used += it }
        }
    }

    fun match(lg: League, topics: List<PreviewTopic>, text: String): PreviewTopic? =
        topics.firstOrNull { t -> t.pid >= 0 && lg.playerOrNull(t.pid)?.let { text.contains(it.name, true) } == true } ?:
            topics.firstOrNull { t -> t.pid < 0 && lg.teams.firstOrNull { it.id == t.teamId }?.let { text.contains(it.school, true) } == true }
}
