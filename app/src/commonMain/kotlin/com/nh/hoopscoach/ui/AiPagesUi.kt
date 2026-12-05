package com.nh.hoopscoach.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nh.hoopscoach.game.AiDesk
import com.nh.hoopscoach.game.League
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A page the AI can write ([AiDesk.Page]): the game's text at once, then the AI's version when it arrives (kept with the
 * save, so it isn't written twice). It writes by itself when auto-generate is on; otherwise there's a button. A draft
 * that fails the fact check keeps the game's text and says why.
 */
@Composable
fun AiWritten(vm: GameViewModel, lg: League, page: AiDesk.Page?, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = T.body, auto: Boolean = true, collapsedLines: Int = 0) {
    page ?: return
    @Suppress("UNUSED_VARIABLE") val rev = vm.rev
    val kept = AiDesk.note(lg, page.key)
    var writing by remember(page.key) { mutableStateOf(false) }
    var why by remember(page.key) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val on = AiDesk.on(lg.ollama, page.feature)
    fun go() {
        if (writing) return
        writing = true
        scope.launch {
            val t = withContext(Dispatchers.Default) { runCatching { page.write(lg.ollama, lg) }.getOrNull() }
            writing = false
            if (t != null && t.isAi) vm.act { AiDesk.keep(it, page.key, t) } else why = t?.fallbackReason?.ifBlank { null } ?: "Kept the game's version"
        }
    }
    LaunchedEffect(page.key) { if (auto && kept == null && AiDesk.auto(lg.ollama, page.feature)) go() }
    androidx.compose.foundation.layout.Column(modifier) {
        // A long page can start folded (a few lines and "More"), so it doesn't stretch the screen.
        var folded by remember(page.key) { mutableStateOf(collapsedLines > 0) }
        Text(kept?.text ?: page.gameText, style = style, color = P.ink, maxLines = if (folded) collapsedLines else Int.MAX_VALUE,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        if (collapsedLines > 0) Text(if (folded) "More" else "Less", style = T.small.copy(fontSize = 11.sp), color = P.accent,
            modifier = Modifier.clickable { folded = !folded }.padding(vertical = 4.dp))
        if (on) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            AiBadge(kept != null, kept?.by.orEmpty(), fallbackReason = if (kept == null) why else "")
            Spacer(Modifier.width(8.dp))
            when {
                writing -> Text("Writing…", style = T.small.copy(fontSize = 11.sp), color = P.accent)
                else -> Text(if (kept == null) "Write with AI" else "Rewrite", style = T.small.copy(fontSize = 11.sp), color = P.accent,
                    modifier = Modifier.clickable { go() }.padding(4.dp))
            }
        }
    }
}

