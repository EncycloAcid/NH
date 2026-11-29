package com.nh.hoopscoach.game

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * AI writing for the pages that used to be game-written only: the season preview magazines, the rivalry pages,
 * the big moments, player and team pages, and Draft Night. Every piece starts from the game's own text and
 * the facts behind it; the AI rewrites it in a livelier voice through [Ollama.groundedGenerate], which checks
 * every name and number against the save. A draft that fails keeps the game's text, with the reason.
 */
object AiDesk {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + AiTraffic.Lane(AiTraffic.Priority.BACKGROUND))

    enum class Feature { PREVIEW, RIVALRY, MOMENTS, PROFILES, DRAFT }

    fun on(config: OllamaConfig, f: Feature): Boolean = config.enabled && when (f) {
        Feature.PREVIEW -> config.seasonPreviews
        Feature.RIVALRY -> config.rivalryWriting
        Feature.MOMENTS -> config.bigMoments
        Feature.PROFILES -> config.profiles
        Feature.DRAFT -> config.draftWriting
    }

    /** Writes on its own (without a button) when auto-generate is on. */
    fun auto(config: OllamaConfig, f: Feature) = on(config, f) && config.autoGenerate

    private fun nano(config: OllamaConfig) = config.provider.equals("nano", true)

    /** How many words to ask for: Gemini Nano answers about 160 words a request. */
    fun words(config: OllamaConfig, want: Int) = if (nano(config)) want.coerceAtMost(140) else want

    /**
     * Rewrites [gameText] as [role] would, for [task], using only [facts] and what the game knows. The reply is the
     * new text (after a TEXT: marker if the model adds one). On a failed check the game's text comes back with the reason.
     */
    suspend fun rewrite(
        config: OllamaConfig,
        lg: League,
        role: String,
        task: String,
        facts: String,
        gameText: String,
        words: Int,
        players: List<Player> = emptyList(),
        preview: Boolean = false,
    ): AiText {
        val w = words(config, words)
        val prompt = buildString {
            appendLine(task)
            appendLine("Use only these facts and the fact sheet; never invent names, numbers, quotes from real people, or results.")
            appendLine("FACTS: $facts")
            appendLine("THE GAME'S DRAFT (keep its facts, improve the writing, vary the sentences, no lists): $gameText")
            appendLine("Write about $w words of finished prose. Reply with:")
            appendLine("TEXT: <the writing>")
        }
        val res = runCatching {
            Ollama.groundedGenerate(config, lg, prompt, system = role, numPredict = (w * 1.6).toInt().coerceIn(120, 900), extraFacts = "$facts GAME DRAFT: $gameText", extraPlayers = players.take(6), preview = preview, lean = true)
        }.getOrNull()?.getOrNull()
        val text = res?.text?.let { clean(it) }.orEmpty()
        return when {
            res == null -> AiText(gameText, false, "", "The AI couldn't be reached")
            !res.isAi || text.length < minOf(40, gameText.length / 2) -> AiText(gameText, false, "", res.fallbackReason.ifBlank { "Kept the game's version" })
            else -> AiText(text, true, res.provider)
        }
    }

    private fun clean(raw: String): String =
        (if (raw.contains("TEXT:", true)) raw.substring(raw.indexOf("TEXT:", ignoreCase = true) + 5) else raw)
            .trim().trim('"').replace(Regex("\\n{3,}"), "\n\n").trim()

    // ---------- kept pages ----------

    fun note(lg: League, key: String): AiNote? = lg.aiNotes[key]

    fun keep(lg: League, key: String, t: AiText) {
        if (!t.isAi) return
        lg.aiNotes[key] = AiNote(t.text, t.provider, lg.season, lg.day)
        // A save shouldn't grow without end: the oldest pages go first.
        if (lg.aiNotes.size > 240) lg.aiNotes.entries.sortedBy { it.value.season * 1000 + it.value.day }.take(lg.aiNotes.size - 200).forEach { lg.aiNotes.remove(it.key) }
    }

    // ---------- the season preview ----------

    @Volatile private var previewSeason = -1

    /**
     * The preview issue, written by the AI when it comes out: the editor's letter, the top storylines and your team
     * report, one section per request (so Gemini Nano gets one it can answer). Once per season unless [force].
     */
    fun maybePreview(config: OllamaConfig, lg: League, force: Boolean = false, done: (() -> Unit)? = null) {
        if (!on(config, Feature.PREVIEW) || (!force && !config.autoGenerate)) return
        val key = lg.season * 10 + if (lg.pro) 1 else 0
        if (!force && previewSeason == key) return
        previewSeason = key
        scope.launch {
            runCatching { if (lg.pro) writeNba(config, lg) else writeCollege(config, lg) }
            done?.invoke()
        }
    }

    private const val EDITOR = "You are the editor of a basketball season-preview magazine with a confident, knowledgeable, readable voice."
    private const val WRITER = "You are a senior writer for a basketball season-preview magazine. You write like a beat reporter who knows every roster."

    private suspend fun writeCollege(config: OllamaConfig, lg: League) {
        val pv = lg.preview?.takeIf { it.season == lg.season } ?: return
        val ranked = pv.proj.entries.sortedBy { it.value.nat }.map { lg.team(it.key) }
        val letterFacts = buildString {
            append("Top teams: ").append(ranked.take(5).joinToString("; ") { "${it.school} No. ${pv.proj.getValue(it.id).nat}" }).append(". ")
            PreviewFacts.offseason(lg, ranked)?.let { append(it).append(' ') }
            append("Your team: ").append(PreviewFacts.brief(lg, lg.user))
        }
        writeLetter(config, lg, pv.letter, letterFacts) { if (it.isAi) { pv.aiLetter = it.text.split(Regex("\\n\\s*\\n")).map { p -> p.trim() }.filter { p -> p.isNotBlank() }; pv.aiLetterBy = it.provider } else pv.aiLetterWhy = it.fallbackReason }
        writeStories(config, lg, pv.stories)
        pv.reports[lg.userTeamId]?.let { r ->
            val t = rewrite(config, lg, WRITER, "Rewrite this team report for ${lg.user.school} in the preseason magazine.",
                PreviewFacts.brief(lg, lg.user), r.overview, 150, lg.rosterOf(lg.user), preview = true)
            if (t.isAi) { pv.aiReports[lg.userTeamId] = t.text; pv.aiLetterBy = pv.aiLetterBy.ifBlank { t.provider } }
        }
    }

    private suspend fun writeNba(config: OllamaConfig, lg: League) {
        val ps = lg.proState ?: return
        val pv = ps.preview?.takeIf { it.season == lg.season } ?: return
        val ranked = NbaPreviews.ranked(lg, pv)
        val letterFacts = buildString {
            append("Title favorites: ").append(ranked.take(5).joinToString("; ") { "the ${it.name}, ${PreviewWriting.percent(pv.proj.getValue(it.id).title)} title chance" }).append(". ")
            PreviewFacts.offseason(lg, ranked)?.let { append(it).append(' ') }
            append("Your team: ").append(PreviewFacts.brief(lg, lg.user))
        }
        writeLetter(config, lg, NbaPreviews.letter(lg, pv), letterFacts) { if (it.isAi) { pv.aiLetter = it.text.split(Regex("\\n\\s*\\n")).map { p -> p.trim() }.filter { p -> p.isNotBlank() }; pv.aiLetterBy = it.provider } else pv.aiLetterWhy = it.fallbackReason }
        writeStories(config, lg, pv.stories)
        pv.reports[lg.userTeamId]?.let { r ->
            val t = rewrite(config, lg, WRITER, "Rewrite this team report for the ${lg.user.name} in the preseason magazine.",
                PreviewFacts.brief(lg, lg.user), r.overview, 150, lg.rosterOf(lg.user), preview = true)
            if (t.isAi) pv.aiReports[lg.userTeamId] = t.text
        }
    }

    private suspend fun writeLetter(config: OllamaConfig, lg: League, letter: List<String>, facts: String, keep: (AiText) -> Unit) {
        val t = rewrite(config, lg, EDITOR, "Write the editor's letter that opens the ${lg.season} season-preview issue: lead with the biggest offseason story, then the title race, then the reader's own team. Three short paragraphs separated by blank lines.",
            facts, letter.joinToString("\n\n"), 220, preview = true)
        keep(t)
    }

    /** The storylines, the biggest first: as many as the provider can carry (Nano does the top three). */
    private suspend fun writeStories(config: OllamaConfig, lg: League, stories: List<Story>) {
        val n = if (nano(config)) 3 else 7
        for (s in stories.take(n)) {
            if (s.isAiGenerated) continue
            val team = lg.teams.getOrNull(s.teamId)
            val facts = listOfNotNull(team?.let { PreviewFacts.brief(lg, it) }, lg.playerOrNull(s.pid)?.let { "Subject: ${PreviewFacts.sketch(lg, it)}; ${PreviewFacts.role(it)}." }).joinToString(" ")
            val t = rewrite(config, lg, WRITER, "Rewrite this preview storyline, headlined \"${s.head}\", as a magazine feature: a strong first sentence, the who and why, and what it means for the season.",
                facts, s.body.replace("\n\n", " "), 170, team?.let { lg.rosterOf(it) }.orEmpty(), preview = true)
            if (t.isAi) { s.body = t.text; s.aiProvider = t.provider; s.fallbackReason = "" } else s.fallbackReason = t.fallbackReason
        }
    }

    // ---------- pages: the game's version, and the AI's rewrite of it ----------

    /** A page the AI can write: its key (kept with the save), the game's own text, and how the AI rewrites it. */
    class Page(val key: String, val feature: Feature, val gameText: String, val write: suspend (OllamaConfig, League) -> AiText)

    private const val ANALYST = "You are a basketball analyst who writes sharp, specific, readable copy."
    private const val SCOUT = "You are an experienced basketball scout writing a player profile."

    /** A team rivalry, as it stands: the series, the streak, the heat, the last meetings. */
    fun rivalryState(lg: League, r: Rivalry): Page {
        val a = lg.team(r.a); val b = lg.team(r.b)
        val title = NbaRivalries.title(lg, r)
        val heat = RivalryHeat.of(lg, r)
        val game = buildString {
            append("$title. ").append(PreviewFacts.series(lg, r, a, b)).append(' ')
            append("It runs ${RivalryHeat.label(heat).lowercase()} right now. ")
            r.meetings.takeLast(3).takeIf { it.isNotEmpty() }?.let { ms ->
                append("Recent meetings: ").append(ms.joinToString("; ") { m -> "${PreviewFacts.short(lg, lg.team(m.winner))} won ${m.ws}-${m.ls}${if (m.ot > 0) " in overtime" else ""}${if (m.playoff) " in the postseason" else ""} (${m.season})" }).append(". ")
            }
            lg.games.filter { !it.played && it.involves(r.a) && it.involves(r.b) }.minByOrNull { it.day }?.let { g ->
                append("Next: ${PreviewFacts.gameWhen(lg, lg.team(g.home), g)}.")
            }
        }.trim()
        val facts = game + " " + PreviewFacts.brief(lg, a) + " " + PreviewFacts.brief(lg, b)
        return Page("rivalry_${minOf(r.a, r.b)}_${maxOf(r.a, r.b)}_${lg.season}_${r.meetings.size}", Feature.RIVALRY, game) { c, l ->
            rewrite(c, l, ANALYST, "Write \"the state of the rivalry\": $title, where it stands and what to watch next.", facts, game, 120, lg.rosterOf(a) + lg.rosterOf(b))
        }
    }

    /** You and your rival: the head-to-head and who has the edge. */
    fun rivalPage(lg: League): Page? {
        val (me, him) = RivalStory.sides(lg) ?: return null
        val r = lg.road ?: return null
        val game = "${me.name} and ${him.name}: ${me.duelWins}-${him.duelWins} head to head, playoff series ${me.seriesWins}-${him.seriesWins}. " +
            "Rings ${me.rings}-${him.rings}, MVPs ${me.mvps}-${him.mvps}, All-Star selections ${me.allStars}-${him.allStars}, career points ${me.pts}-${him.pts}. ${RivalStory.verdict(lg)}"
        val players = listOfNotNull(lg.hero, Rival.player(lg))
        return Page("rival_${lg.season}_${r.duels.size}_${r.rivalSeriesW + r.rivalSeriesL}", Feature.RIVALRY, game) { c, l ->
            rewrite(c, l, ANALYST, "Write the state of the rivalry between ${me.name} and his class rival ${him.name}: who has the edge and why.", game, game, 120, players)
        }
    }

    /** His trash talk before a duel, as a social post. */
    fun jab(lg: League, gameId: Int, text: String): Page {
        val rv = Rival.player(lg); val h = lg.hero
        val facts = "${rv?.name} is ${h?.name}'s class rival. Head to head: ${Rival.record(lg).let { "${it.first}-${it.second}" }} for ${h?.last}. ${RivalStory.verdict(lg)}"
        return Page("jab_${lg.season}_$gameId", Feature.RIVALRY, text) { c, l ->
            rewrite(c, l, "You are ${rv?.name}, a cocky young basketball star posting on social media.", "Rewrite this trash-talk post aimed at ${h?.name} before tomorrow's game. One or two sentences, under 35 words, no hashtags.", facts, text, 30, listOfNotNull(h, rv))
        }
    }

    /** The scouting bio on a player card. */
    fun playerBio(lg: League, p: Player): Page {
        val t = lg.teams.getOrNull(p.teamId)
        val honors = p.awards.filterNot { it.substringAfter(' ').startsWith("Draft #") }.takeLast(4)
        val game = buildString {
            append(PreviewFacts.sketch(lg, p).replaceFirstChar { it.uppercase() }).append(". ")
            append("He's ${PreviewFacts.role(p)}, and ${PreviewFacts.tier(lg, p)}. ")
            if (p.hometown.isNotBlank()) append("He's from ${p.hometown}. ")
            if (p.stats.gp > 0) append("This season: ${PreviewFacts.statLine(p.stats)} a game in ${p.stats.gp} games. ")
            if (honors.isNotEmpty()) append("Honors: ${honors.joinToString(", ")}. ")
            if (p.out) append("He's out with ${p.injury.ifBlank { "an injury" }}. ")
            t?.let { append("He plays for ${PreviewFacts.name(lg, it)}.") }
        }.trim()
        return Page("bio_${p.id}_${lg.season}_${lg.day / 14}", Feature.PROFILES, game) { c, l ->
            rewrite(c, l, SCOUT, "Write a scouting profile of ${p.name}: how he plays, what he does best, what to watch.", game, game, 120, listOf(p))
        }
    }

    /** The team identity write-up on a team page. */
    fun teamIdentity(lg: League, t: Team): Page {
        val game = buildString {
            append(PreviewFacts.identity(lg, t)).append(' ')
            if (t.w + t.l > 0 && lg.phase != Phase.OFFSEASON && lg.phase != Phase.WRAP_UP) append("This season: ${t.w}-${t.l}. ")
            PreviewFacts.lastSeason(lg, t)?.let { append("Last season ${PreviewFacts.name(lg, t)} $it. ") }
            lg.rosterOf(t).sortedByDescending { it.ovr }.take(2).forEach { append("${PreviewFacts.sketch(lg, it).replaceFirstChar { c -> c.uppercase() }}: ${PreviewFacts.role(it)}. ") }
            append("Head coach: ${PreviewFacts.coach(lg, t)}.")
        }.trim()
        return Page("team_${t.id}_${lg.season}_${lg.day / 14}", Feature.PROFILES, game) { c, l ->
            rewrite(c, l, ANALYST, "Write the identity of ${PreviewFacts.name(lg, t)}: how they play, who they lean on, and where the season is headed.", PreviewFacts.brief(lg, t) + " " + game, game, 140, lg.rosterOf(t))
        }
    }

    /** Your career, so far. */
    fun yourStory(lg: League): Page? {
        val h = lg.hero ?: return null
        val r = lg.road ?: return null
        val pro = h.career.filter { it.cls == PRO_YEAR }
        val game = buildString {
            append("${h.name}, from ${h.hometown}. ")
            if (r.collegeSchools.isNotBlank()) append("College: ${r.collegeSchools}. ")
            h.career.filter { it.s.gp > 0 }.takeLast(4).forEach { y ->
                append("${y.season}: ${y.team}" + (if (y.result.isNotBlank()) ", ${y.result}" else "") + ". ")
            }
            if (r.draftPick > 0) append("Drafted No. ${r.draftPick}. ")
            if (pro.isNotEmpty()) append("${pro.size} pro ${if (pro.size == 1) "season" else "seasons"} so far. ")
            if (r.allStars + r.rings + r.mvps > 0) append("All-Star ${r.allStars}, rings ${r.rings}, MVPs ${r.mvps}. ")
            RivalStory.verdict(lg).takeIf { it.isNotBlank() }?.let { append("Against his rival: $it") }
        }.trim()
        return Page("story_${h.id}_${lg.season}_${lg.day / 21}", Feature.PROFILES, game) { c, l ->
            rewrite(c, l, "You are a feature writer profiling a basketball player's career.", "Write the story of ${h.name}'s career so far, in the second person (\"you\").", game, game, 160, listOf(h))
        }
    }

    /** Your combine, written up. */
    fun combine(lg: League): Page? {
        val r = lg.road ?: return null
        val c = r.combine ?: return null
        val game = "${Combine.line(c)}. " + c.notes.take(3).joinToString(" ") { "$it." } +
            when { c.move > 0 -> " Up ${c.move} spots on the big board, to No. ${r.combineAfter}."; c.move < 0 -> " Down ${-c.move} spots, to No. ${r.combineAfter}."; else -> " Holding at No. ${r.combineAfter}." }
        return Page("combine_${r.combineSeason}_${lg.heroId}", Feature.DRAFT, game) { cfg, l ->
            rewrite(cfg, l, SCOUT, "Write a draft-combine report on ${lg.hero?.name}: what the measurements and drills say, and what teams will make of it.", game, game, 120, listOfNotNull(lg.hero))
        }
    }

    /** "A-" for a pick: how far he went from where the board had him. */
    fun pickGrade(pick: Int, board: Int): String {
        val d = pick - board
        return when { d >= 8 -> "A"; d >= 4 -> "A-"; d >= 1 -> "B+"; d >= -2 -> "B"; d >= -6 -> "B-"; d >= -12 -> "C+"; else -> "C" }
    }

    /** Your Draft Night: where you went, how it graded, and the top of the draft. */
    fun yourDraft(lg: League): Page? {
        val h = lg.hero ?: return null
        val r = lg.road ?: return null
        val pick = r.draftPick.takeIf { it > 0 } ?: return null
        val t = lg.teams.getOrNull(if (h.teamId >= 0) h.teamId else h.lastTeam) ?: return null
        val board = r.draftRank.takeIf { it > 0 } ?: pick
        val grade = pickGrade(pick, board)
        val top = lg.draftHistory.filter { it.season == r.draftSeason || it.season == lg.season }.sortedBy { it.pick }.take(5)
        val game = buildString {
            append("${PreviewFacts.Name(lg, t)} took ${h.name} No. $pick. He was No. $board on the final big board. ")
            append("He's ${PreviewFacts.role(h)}. Grade: $grade. ")
            if (top.isNotEmpty()) append("The top of the draft: ").append(top.joinToString("; ") { "No. ${it.pick} ${it.playerName}${if (it.nba.isNotBlank()) " to ${it.nba}" else ""}" }).append('.')
        }.trim()
        return Page("draft_${h.id}_$pick", Feature.DRAFT, game) { c, l ->
            rewrite(c, l, ANALYST, "Write the Draft Night analysis of ${h.name}'s pick: the fit, the value and the grade ($grade). Keep the grade.", game, game, 130, listOf(h))
        }
    }

    /** Your class on the NBA coach's Draft Night: each pick and the night's grade. */
    fun draftClass(lg: League, dn: DraftState): Page? {
        val mine = dn.log.filter { it.teamId == lg.userTeamId }.takeIf { it.isNotEmpty() } ?: return null
        val grade = DraftNight.teamGrades(dn)[lg.userTeamId]?.second ?: ""
        val game = mine.joinToString(" ") { m ->
            val p = lg.playerOrNull(m.pid)
            "No. ${m.pick}: ${m.name} (${m.pos}), No. ${m.rank} on the board, grade ${m.grade}" + (p?.let { ", ${PreviewFacts.role(it)}" } ?: "") + "."
        } + (if (grade.isNotBlank()) " The night's grade: $grade." else "")
        return Page("draftclass_${dn.season}_${lg.userTeamId}_${mine.size}", Feature.DRAFT, game) { c, l ->
            rewrite(c, l, ANALYST, "Write the Draft Night analysis of the ${lg.user.name}' class: each pick, the fit and the value. Keep every grade.", game, game, 150, mine.mapNotNull { lg.playerOrNull(it.pid) })
        }
    }

    // ---------- big moments ----------

    /** A ceremony's letter, rewritten (its stats, tributes and choices stay the game's). */
    suspend fun ceremonyLetter(config: OllamaConfig, lg: League, c: Ceremony): AiText {
        val facts = "${c.kicker}: ${c.title}. ${c.sub}. " + c.statLabels.zip(c.statValues).joinToString("; ") { (l, v) -> "${l.lowercase()} $v" } +
            ". Coverage: " + c.coverage.take(3).joinToString(" / ")
        return rewrite(config, lg, "You write the words spoken at basketball's biggest moments: heartfelt, specific and never generic.",
            "Rewrite \"${c.letterTitle}\" for this moment (${c.title}). First person where the draft is first person. Several short paragraphs separated by blank lines.",
            facts, c.letter.joinToString("\n\n"), 220, listOfNotNull(lg.hero))
    }
}

