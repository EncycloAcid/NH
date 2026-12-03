package com.nh.hoopscoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nh.hoopscoach.game.League
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Dispatches to a per-provider settings panel (each is its own composable for ART verify limits).
 */
@Composable
fun AiProviderConfigSection(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    testStatus: String,
    onTestStatus: (String) -> Unit,
    testSuccess: Boolean,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean,
    onConfiguring: (Boolean) -> Unit,
    downloadingModel: String?,
    onDownloadingModel: (String?) -> Unit,
    availableModels: List<String>,
    onAvailableModels: (List<String>) -> Unit,
    onShowGoogleLogin: () -> Unit,
    onShowOpenAiLogin: () -> Unit,
    onShowAnthropicLogin: () -> Unit,
    onShowGroqLogin: () -> Unit,
    onShowDeepseekLogin: () -> Unit,
    onShowOpenRouterLogin: () -> Unit,
    onShowCerebrasLogin: () -> Unit,
    onShowMistralLogin: () -> Unit,
) {
    when (lg.ollama.provider.lowercase()) {
        "nano" -> NanoProviderPanel(vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess)
        "google" -> GoogleAiProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            onShowLogin = onShowGoogleLogin,
        )
        "openai" -> OpenAiProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            onShowLogin = onShowOpenAiLogin,
        )
        "anthropic" -> AnthropicAiProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            onShowLogin = onShowAnthropicLogin,
        )
        "groq" -> GroqAiProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            onShowLogin = onShowGroqLogin,
        )
        "deepseek" -> DeepseekAiProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            onShowLogin = onShowDeepseekLogin,
        )
        "openrouter" -> FreeCompatProviderPanel(
            title = "OPENROUTER AI (FREE MODELS)",
            blurb = "Route free community models (:free) — Llama, Gemma, Mistral, Qwen — with one OpenRouter key.",
            letter = "R",
            configured = lg.ollama.isOpenRouterSignedIn,
            displayName = lg.ollama.openRouterDisplayEmail,
            statusLine = "OpenRouter key saved",
            promptTitle = "Add OpenRouter key (free models)",
            promptBlurb = "Free :free models — create a key at openrouter.ai and paste it.",
            configureLabel = "Add OpenRouter key",
            keyLabel = "Access key from account",
            keyPlaceholder = "sk-or-...",
            rawKey = lg.ollama.openRouterApiKey,
            onRawKey = { k -> vm.act { it.ollama.openRouterApiKey = k } },
            onRemove = {
                vm.act { it.ollama.openRouterApiKey = ""; it.ollama.openRouterAccountEmail = "" }
                vm.toast("OpenRouter key removed")
            },
            models = buildList {
                val cur = lg.ollama.openRouterModel
                if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.OPENROUTER_MODELS.none { it.id.equals(cur, true) }) {
                    add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
                }
                addAll(com.nh.hoopscoach.game.Ollama.OPENROUTER_MODELS)
            },
            selectedModelId = lg.ollama.openRouterModel,
            modelPickerLabel = if (lg.ollama.autoPickModel) "OpenRouter model (auto)" else "OpenRouter model",
            onPickModel = { id -> vm.act { it.ollama.autoPickModel = false; it.ollama.openRouterModel = id } },
            testing = testing,
            onShowLogin = onShowOpenRouterLogin,
            onTest = {
                onTesting(true)
                onTestStatus("Contacting OpenRouter...")
                scope.launch {
                    val res = com.nh.hoopscoach.game.Ollama.testOpenRouterConnection(lg.ollama.openRouterApiKey)
                    onTesting(false)
                    res.onSuccess {
                        onTestSuccess(true)
                        onTestStatus("Connected to OpenRouter successfully!")
                        vm.toast("OpenRouter connected!")
                    }.onFailure { err ->
                        onTestSuccess(false)
                        onTestStatus(err.message ?: "Could not connect to OpenRouter")
                    }
                }
            },
        )
        "cerebras" -> FreeCompatProviderPanel(
            title = "CEREBRAS AI (FREE TIER)",
            blurb = "Ultra-fast free-tier Llama on Cerebras — great when Gemini or Groq are rate-limited.",
            letter = "Z",
            configured = lg.ollama.isCerebrasSignedIn,
            displayName = lg.ollama.cerebrasDisplayEmail,
            statusLine = "Cerebras key saved",
            promptTitle = "Add Cerebras key (free tier)",
            promptBlurb = "Free tier — create a key at cloud.cerebras.ai and paste it.",
            configureLabel = "Add Cerebras key",
            keyLabel = "Access key from account",
            keyPlaceholder = "csk-...",
            rawKey = lg.ollama.cerebrasApiKey,
            onRawKey = { k -> vm.act { it.ollama.cerebrasApiKey = k } },
            onRemove = {
                vm.act { it.ollama.cerebrasApiKey = ""; it.ollama.cerebrasAccountEmail = "" }
                vm.toast("Cerebras key removed")
            },
            models = buildList {
                val cur = lg.ollama.cerebrasModel
                if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.CEREBRAS_MODELS.none { it.id.equals(cur, true) }) {
                    add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
                }
                addAll(com.nh.hoopscoach.game.Ollama.CEREBRAS_MODELS)
            },
            selectedModelId = lg.ollama.cerebrasModel,
            modelPickerLabel = if (lg.ollama.autoPickModel) "Cerebras model (auto)" else "Cerebras model",
            onPickModel = { id -> vm.act { it.ollama.autoPickModel = false; it.ollama.cerebrasModel = id } },
            testing = testing,
            onShowLogin = onShowCerebrasLogin,
            onTest = {
                onTesting(true)
                onTestStatus("Contacting Cerebras...")
                scope.launch {
                    val res = com.nh.hoopscoach.game.Ollama.testCerebrasConnection(lg.ollama.cerebrasApiKey)
                    onTesting(false)
                    res.onSuccess {
                        onTestSuccess(true)
                        onTestStatus("Connected to Cerebras successfully!")
                        vm.toast("Cerebras connected!")
                    }.onFailure { err ->
                        onTestSuccess(false)
                        onTestStatus(err.message ?: "Could not connect to Cerebras")
                    }
                }
            },
        )
        "mistral" -> FreeCompatProviderPanel(
            title = "MISTRAL AI (FREE TIER)",
            blurb = "Mistral free-tier Small / Nemo / Ministral — solid free cloud alternative to Gemini.",
            letter = "M",
            configured = lg.ollama.isMistralSignedIn,
            displayName = lg.ollama.mistralDisplayEmail,
            statusLine = "Mistral key saved",
            promptTitle = "Add Mistral key (free tier)",
            promptBlurb = "Free tier — create a key at console.mistral.ai and paste it.",
            configureLabel = "Add Mistral key",
            keyLabel = "Access key from account",
            keyPlaceholder = "…",
            rawKey = lg.ollama.mistralApiKey,
            onRawKey = { k -> vm.act { it.ollama.mistralApiKey = k } },
            onRemove = {
                vm.act { it.ollama.mistralApiKey = ""; it.ollama.mistralAccountEmail = "" }
                vm.toast("Mistral key removed")
            },
            models = buildList {
                val cur = lg.ollama.mistralModel
                if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.MISTRAL_MODELS.none { it.id.equals(cur, true) }) {
                    add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
                }
                addAll(com.nh.hoopscoach.game.Ollama.MISTRAL_MODELS)
            },
            selectedModelId = lg.ollama.mistralModel,
            modelPickerLabel = if (lg.ollama.autoPickModel) "Mistral model (auto)" else "Mistral model",
            onPickModel = { id -> vm.act { it.ollama.autoPickModel = false; it.ollama.mistralModel = id } },
            testing = testing,
            onShowLogin = onShowMistralLogin,
            onTest = {
                onTesting(true)
                onTestStatus("Contacting Mistral...")
                scope.launch {
                    val res = com.nh.hoopscoach.game.Ollama.testMistralConnection(lg.ollama.mistralApiKey)
                    onTesting(false)
                    res.onSuccess {
                        onTestSuccess(true)
                        onTestStatus("Connected to Mistral successfully!")
                        vm.toast("Mistral connected!")
                    }.onFailure { err ->
                        onTestSuccess(false)
                        onTestStatus(err.message ?: "Could not connect to Mistral")
                    }
                }
            },
        )
        else -> LocalOllamaProviderPanel(
            vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess,
            configuring = configuring,
            onConfiguring = onConfiguring,
            downloadingModel = downloadingModel,
            onDownloadingModel = onDownloadingModel,
            availableModels = availableModels,
            onAvailableModels = onAvailableModels,
            onShowLogin = {},
        )
    }
}

/** Compact settings UI for OpenAI-compatible free/cheap providers (OpenRouter, Cerebras, Mistral). */
@Composable
fun FreeCompatProviderPanel(
    title: String,
    blurb: String,
    letter: String,
    configured: Boolean,
    displayName: String,
    statusLine: String,
    promptTitle: String,
    promptBlurb: String,
    configureLabel: String,
    keyLabel: String,
    keyPlaceholder: String,
    rawKey: String,
    onRawKey: (String) -> Unit,
    onRemove: () -> Unit,
    models: List<com.nh.hoopscoach.game.Ollama.CloudModel>,
    selectedModelId: String,
    modelPickerLabel: String,
    onPickModel: (String) -> Unit,
    testing: Boolean,
    onShowLogin: () -> Unit,
    onTest: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    val auto = modelPickerLabel.contains("(auto)", ignoreCase = true)
    Text(title, style = T.label.copy(fontSize = 10.sp), color = P.accent)
    Spacer(Modifier.height(4.dp))
    Text(blurb, style = T.small, color = P.sub)
    Spacer(Modifier.height(10.dp))
    CloudApiKeyCard(
        letter = letter,
        configured = configured,
        displayName = displayName,
        statusLine = statusLine,
        promptTitle = promptTitle,
        promptBlurb = promptBlurb,
        configureLabel = configureLabel,
        onConfigure = onShowLogin,
        onRemove = onRemove,
    )
    Spacer(Modifier.height(12.dp))
    val idx = models.indexOfFirst { it.id.equals(selectedModelId, true) }.coerceAtLeast(0)
    Picker(
        label = modelPickerLabel,
        current = models[idx].name,
        options = models.map { it.name to "${it.tag} — ${it.description}" },
        display = "${if (auto) "Auto · " else ""}${models[idx].name} · ${models[idx].tag}",
    ) { i -> onPickModel(models[i].id) }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth().clickable { showAdvancedSettings = !showAdvancedSettings }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced access key",
            style = T.label.copy(fontSize = 11.sp),
            color = P.sub,
            modifier = Modifier.weight(1f),
        )
    }
    if (showAdvancedSettings) {
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().background(P.surface2, RoundedCornerShape(8.dp)).padding(10.dp)) {
            Text(keyLabel, style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = rawKey,
                onValueChange = onRawKey,
                singleLine = true,
                placeholder = { Text(keyPlaceholder, color = P.faint) },
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Text(
                        if (showKey) "HIDE" else "SHOW",
                        style = T.label.copy(fontSize = 10.sp),
                        color = P.accent,
                        modifier = Modifier.clickable { showKey = !showKey }.padding(8.dp),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors(),
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = if (testing) "Testing..." else "Test Connection",
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing && configured,
                onClick = onTest,
            )
        }
    }
}

@Composable
fun GoogleAiProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showGoogleKey by remember { mutableStateOf(false) }

        Text("GOOGLE GEMINI AI (CLOUD)", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Fast cloud AI with a generous free tier. Generates rich articles in 1-2 seconds with zero phone battery or memory overhead.", style = T.small, color = P.sub)
        Spacer(Modifier.height(10.dp))

        if (lg.ollama.isGoogleSignedIn) {
            // Connected Account Profile Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(10.dp))
                    .border(1.5.dp, P.good.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(P.good.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("G", style = T.head.copy(fontSize = 16.sp), color = P.good)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                lg.ollama.googleDisplayEmail,
                                style = T.bodyB,
                                color = P.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Tag("CONNECTED", P.good)
                        }
                        Text("Gemini developer key saved", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Reconnect", Modifier.weight(1f)) {
                        onShowLogin()
                    }
                    SecondaryButton("Disconnect", Modifier.weight(1f)) {
                        vm.act {
                            it.ollama.googleSignedIn = false
                            it.ollama.googleApiKey = ""
                            it.ollama.googleAccountEmail = ""
                            it.ollama.googleAccountPassword = ""
                            it.ollama.googleAccountName = ""
                        }
                        vm.toast("Gemini key removed")
                    }
                }
            }
        } else {
            // Configure Gemini API Prompt Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(10.dp))
                    .border(1.dp, P.faint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(P.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("G", style = T.head.copy(fontSize = 16.sp), color = P.accent)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Add Gemini developer key", style = T.bodyB, color = P.ink)
                        Text("Gemini Advanced chat cannot power this game. Get a free AI Studio developer key instead.", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Add Gemini developer key", Modifier.fillMaxWidth()) {
                    onShowLogin()
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val gModels = buildList {
            val cur = lg.ollama.googleModel
            if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.GOOGLE_MODELS.none { it.id.equals(cur, true) }) {
                add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
            }
            addAll(com.nh.hoopscoach.game.Ollama.GOOGLE_MODELS)
        }
        val gIdx = gModels.indexOfFirst { it.id.equals(lg.ollama.googleModel, true) }.coerceAtLeast(0)
        Picker(
            label = if (lg.ollama.autoPickModel) "Gemini model (auto)" else "Gemini model",
            current = gModels[gIdx].name,
            options = gModels.map { it.name to "${it.tag} — ${it.description}" },
            display = "${if (lg.ollama.autoPickModel) "Auto · " else ""}${gModels[gIdx].name} · ${gModels[gIdx].tag}",
        ) { i -> vm.act {
            it.ollama.autoPickModel = false
            it.ollama.googleModel = gModels[i].id
        } }

        Spacer(Modifier.height(10.dp))
        // Advanced & developer toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAdvancedSettings = !showAdvancedSettings }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced access key",
                style = T.label.copy(fontSize = 11.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
            )
        }

        if (showAdvancedSettings) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text("Access key from Google account", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.googleApiKey,
                    onValueChange = { k ->
                        vm.act {
                            it.ollama.googleApiKey = k
                            if (k.isNotBlank()) it.ollama.googleSignedIn = true
                        }
                    },
                    singleLine = true,
                    placeholder = { Text("AIzaSy...", color = P.faint) },
                    visualTransformation = if (showGoogleKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            if (showGoogleKey) "HIDE" else "SHOW",
                            style = T.label.copy(fontSize = 10.sp),
                            color = P.accent,
                            modifier = Modifier.clickable { showGoogleKey = !showGoogleKey }.padding(8.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (testing) "Testing..." else "Test Connection",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !testing && lg.ollama.isGoogleSignedIn,
                ) {
                    onTesting(true)
                    onTestStatus("Contacting Google Gemini...")
                    scope.launch {
                        val res = com.nh.hoopscoach.game.Ollama.testGoogleConnection(lg.ollama.googleApiKey, lg.ollama.googleAccountEmail)
                        onTesting(false)
                        res.onSuccess {
                            onTestSuccess(true)
                            onTestStatus("Connected to Google AI successfully!")
                            vm.toast("Google Gemini connected!")
                        }.onFailure { err ->
                            onTestSuccess(false)
                            onTestStatus(err.message ?: "Could not connect to Google AI")
                        }
                    }
                }
            }
        }
}

@Composable
fun OpenAiProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showOpenAiKey by remember { mutableStateOf(false) }

        Text("OPENAI CHATGPT AI (CLOUD)", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("ChatGPT Plus cannot power this game. Use an OpenAI developer key (separate billing) for commentary and storylines.", style = T.small, color = P.sub)
        Spacer(Modifier.height(10.dp))

        if (lg.ollama.isOpenAiSignedIn) {
            // Connected Account Profile Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(10.dp))
                    .border(1.5.dp, P.good.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(P.good.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("O", style = T.head.copy(fontSize = 16.sp), color = P.good)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                lg.ollama.openAiDisplayEmail,
                                style = T.bodyB,
                                color = P.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Tag("CONNECTED", P.good)
                        }
                        Text("OpenAI developer key saved", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Reconnect", Modifier.weight(1f)) {
                        onShowLogin()
                    }
                    SecondaryButton("Disconnect", Modifier.weight(1f)) {
                        vm.act {
                            it.ollama.openAiSignedIn = false
                            it.ollama.openAiApiKey = ""
                            it.ollama.openAiAccountEmail = ""
                            it.ollama.openAiAccountPassword = ""
                            it.ollama.openAiAccountName = ""
                        }
                        vm.toast("OpenAI key removed")
                    }
                }
            }
        } else {
            // Configure OpenAI API Prompt Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(10.dp))
                    .border(1.dp, P.faint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(P.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("O", style = T.head.copy(fontSize = 16.sp), color = P.accent)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Add OpenAI developer key", style = T.bodyB, color = P.ink)
                        Text("ChatGPT Plus cannot power this game. Add a separate OpenAI developer key.", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Add OpenAI developer key", Modifier.fillMaxWidth()) {
                    onShowLogin()
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val oModels = buildList {
            val cur = lg.ollama.openAiModel
            if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.OPENAI_MODELS.none { it.id.equals(cur, true) }) {
                add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
            }
            addAll(com.nh.hoopscoach.game.Ollama.OPENAI_MODELS)
        }
        val oIdx = oModels.indexOfFirst { it.id.equals(lg.ollama.openAiModel, true) }.coerceAtLeast(0)
        Picker(
            label = if (lg.ollama.autoPickModel) "ChatGPT model (auto)" else "ChatGPT model",
            current = oModels[oIdx].name,
            options = oModels.map { it.name to "${it.tag} — ${it.description}" },
            display = "${if (lg.ollama.autoPickModel) "Auto · " else ""}${oModels[oIdx].name} · ${oModels[oIdx].tag}",
        ) { i -> vm.act {
            it.ollama.autoPickModel = false
            it.ollama.openAiModel = oModels[i].id
        } }

        Spacer(Modifier.height(10.dp))
        // Advanced & developer toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAdvancedSettings = !showAdvancedSettings }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced Key & Custom Endpoint",
                style = T.label.copy(fontSize = 11.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
            )
        }

        if (showAdvancedSettings) {
            Spacer(Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text("Access key from OpenAI account", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.openAiApiKey,
                    onValueChange = { k ->
                        vm.act {
                            it.ollama.openAiApiKey = k
                            if (k.isNotBlank()) it.ollama.openAiSignedIn = true
                        }
                    },
                    singleLine = true,
                    placeholder = { Text("sk-proj-...", color = P.faint) },
                    visualTransformation = if (showOpenAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            if (showOpenAiKey) "HIDE" else "SHOW",
                            style = T.label.copy(fontSize = 10.sp),
                            color = P.accent,
                            modifier = Modifier.clickable { showOpenAiKey = !showOpenAiKey }.padding(8.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Custom Endpoint (Optional)", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.customEndpoint,
                    onValueChange = { ep -> vm.act { it.ollama.customEndpoint = ep } },
                    singleLine = true,
                    placeholder = { Text("https://api.openai.com/v1/chat/completions", color = P.faint) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (testing) "Testing..." else "Test Connection",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !testing && lg.ollama.isOpenAiSignedIn,
                ) {
                    onTesting(true)
                    onTestStatus("Contacting OpenAI...")
                    scope.launch {
                        val res = com.nh.hoopscoach.game.Ollama.testOpenAiConnection(lg.ollama.openAiApiKey, lg.ollama.customEndpoint, lg.ollama.openAiAccountEmail)
                        onTesting(false)
                        res.onSuccess {
                            onTestSuccess(true)
                            onTestStatus("Connected to OpenAI successfully!")
                            vm.toast("ChatGPT connected!")
                        }.onFailure { err ->
                            onTestSuccess(false)
                            onTestStatus(err.message ?: "Could not connect to OpenAI")
                        }
                    }
                }
            }
        }
}

@Composable
fun AnthropicAiProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showAnthropicKey by remember { mutableStateOf(false) }

        Text("ANTHROPIC CLAUDE AI (CLOUD)", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Claude for sharp beat writing. Haiku stays cheap; Sonnet for richer dynasty copy.", style = T.small, color = P.sub)
        Spacer(Modifier.height(10.dp))
        CloudApiKeyCard(
            letter = "C",
            configured = lg.ollama.isAnthropicSignedIn,
            displayName = lg.ollama.anthropicDisplayEmail,
            statusLine = "Claude developer key saved",
            promptTitle = "Add Claude developer key",
            promptBlurb = "Claude Pro chat cannot power this game. Add a Console developer key, or use free Groq / OpenRouter.",
            configureLabel = "Add Claude developer key",
            onConfigure = { onShowLogin() },
            onRemove = {
                vm.act {
                    it.ollama.anthropicApiKey = ""
                    it.ollama.anthropicAccountEmail = ""
                }
                vm.toast("Claude key removed")
            },
        )
        Spacer(Modifier.height(12.dp))
        val aModels = buildList {
            val cur = lg.ollama.anthropicModel
            if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.ANTHROPIC_MODELS.none { it.id.equals(cur, true) }) {
                add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
            }
            addAll(com.nh.hoopscoach.game.Ollama.ANTHROPIC_MODELS)
        }
        val aIdx = aModels.indexOfFirst { it.id.equals(lg.ollama.anthropicModel, true) }.coerceAtLeast(0)
        Picker(
            label = if (lg.ollama.autoPickModel) "Claude model (auto)" else "Claude model",
            current = aModels[aIdx].name,
            options = aModels.map { it.name to "${it.tag} — ${it.description}" },
            display = "${if (lg.ollama.autoPickModel) "Auto · " else ""}${aModels[aIdx].name} · ${aModels[aIdx].tag}",
        ) { i -> vm.act {
            it.ollama.autoPickModel = false
            it.ollama.anthropicModel = aModels[i].id
        } }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showAdvancedSettings = !showAdvancedSettings }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced access key",
                style = T.label.copy(fontSize = 11.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
            )
        }
        if (showAdvancedSettings) {
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(P.surface2, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("Access key from Anthropic account", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.anthropicApiKey,
                    onValueChange = { k -> vm.act { it.ollama.anthropicApiKey = k } },
                    singleLine = true,
                    placeholder = { Text("sk-ant-...", color = P.faint) },
                    visualTransformation = if (showAnthropicKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            if (showAnthropicKey) "HIDE" else "SHOW",
                            style = T.label.copy(fontSize = 10.sp),
                            color = P.accent,
                            modifier = Modifier.clickable { showAnthropicKey = !showAnthropicKey }.padding(8.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (testing) "Testing..." else "Test Connection",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !testing && lg.ollama.isAnthropicSignedIn,
                ) {
                    onTesting(true)
                    onTestStatus("Contacting Anthropic...")
                    scope.launch {
                        val res = com.nh.hoopscoach.game.Ollama.testAnthropicConnection(lg.ollama.anthropicApiKey)
                        onTesting(false)
                        res.onSuccess {
                            onTestSuccess(true)
                            onTestStatus("Connected to Claude successfully!")
                            vm.toast("Claude connected!")
                        }.onFailure { err ->
                            onTestSuccess(false)
                            onTestStatus(err.message ?: "Could not connect to Claude")
                        }
                    }
                }
            }
        }
}

@Composable
fun GroqAiProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showGroqKey by remember { mutableStateOf(false) }

        Text("GROQ AI (CLOUD)", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Very fast free-tier Llama and Gemma models. Great when Gemini hits rate limits.", style = T.small, color = P.sub)
        Spacer(Modifier.height(10.dp))
        CloudApiKeyCard(
            letter = "Q",
            configured = lg.ollama.isGroqSignedIn,
            displayName = lg.ollama.groqDisplayEmail,
            statusLine = "Groq key saved",
            promptTitle = "Add Groq key (free tier)",
            promptBlurb = "Free tier — create a key at console.groq.com and paste it.",
            configureLabel = "Add Groq key",
            onConfigure = { onShowLogin() },
            onRemove = {
                vm.act {
                    it.ollama.groqApiKey = ""
                    it.ollama.groqAccountEmail = ""
                }
                vm.toast("Groq key removed")
            },
        )
        Spacer(Modifier.height(12.dp))
        val qModels = buildList {
            val cur = lg.ollama.groqModel
            if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.GROQ_MODELS.none { it.id.equals(cur, true) }) {
                add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
            }
            addAll(com.nh.hoopscoach.game.Ollama.GROQ_MODELS)
        }
        val qIdx = qModels.indexOfFirst { it.id.equals(lg.ollama.groqModel, true) }.coerceAtLeast(0)
        Picker(
            label = if (lg.ollama.autoPickModel) "Groq model (auto)" else "Groq model",
            current = qModels[qIdx].name,
            options = qModels.map { it.name to "${it.tag} — ${it.description}" },
            display = "${if (lg.ollama.autoPickModel) "Auto · " else ""}${qModels[qIdx].name} · ${qModels[qIdx].tag}",
        ) { i -> vm.act {
            it.ollama.autoPickModel = false
            it.ollama.groqModel = qModels[i].id
        } }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showAdvancedSettings = !showAdvancedSettings }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced access key",
                style = T.label.copy(fontSize = 11.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
            )
        }
        if (showAdvancedSettings) {
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(P.surface2, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("Access key from Groq account", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.groqApiKey,
                    onValueChange = { k -> vm.act { it.ollama.groqApiKey = k } },
                    singleLine = true,
                    placeholder = { Text("gsk_...", color = P.faint) },
                    visualTransformation = if (showGroqKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            if (showGroqKey) "HIDE" else "SHOW",
                            style = T.label.copy(fontSize = 10.sp),
                            color = P.accent,
                            modifier = Modifier.clickable { showGroqKey = !showGroqKey }.padding(8.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (testing) "Testing..." else "Test Connection",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !testing && lg.ollama.isGroqSignedIn,
                ) {
                    onTesting(true)
                    onTestStatus("Contacting Groq...")
                    scope.launch {
                        val res = com.nh.hoopscoach.game.Ollama.testGroqConnection(lg.ollama.groqApiKey)
                        onTesting(false)
                        res.onSuccess {
                            onTestSuccess(true)
                            onTestStatus("Connected to Groq successfully!")
                            vm.toast("Groq connected!")
                        }.onFailure { err ->
                            onTestSuccess(false)
                            onTestStatus(err.message ?: "Could not connect to Groq")
                        }
                    }
                }
            }
        }
}

@Composable
fun DeepseekAiProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showDeepseekKey by remember { mutableStateOf(false) }

        Text("DEEPSEEK AI (CLOUD)", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Very cheap cloud chat — strong for recaps and quotes without Gemini quotas.", style = T.small, color = P.sub)
        Spacer(Modifier.height(10.dp))
        CloudApiKeyCard(
            letter = "D",
            configured = lg.ollama.isDeepseekSignedIn,
            displayName = lg.ollama.deepseekDisplayEmail,
            statusLine = "DeepSeek key saved",
            promptTitle = "Add DeepSeek key",
            promptBlurb = "Create a key at platform.deepseek.com and paste it.",
            configureLabel = "Add DeepSeek key",
            onConfigure = { onShowLogin() },
            onRemove = {
                vm.act {
                    it.ollama.deepseekApiKey = ""
                    it.ollama.deepseekAccountEmail = ""
                }
                vm.toast("DeepSeek key removed")
            },
        )
        Spacer(Modifier.height(12.dp))
        val dModels = buildList {
            val cur = lg.ollama.deepseekModel
            if (cur.isNotBlank() && com.nh.hoopscoach.game.Ollama.DEEPSEEK_MODELS.none { it.id.equals(cur, true) }) {
                add(com.nh.hoopscoach.game.Ollama.CloudModel(cur, cur, "Selected", "From provider list — stays until you change it."))
            }
            addAll(com.nh.hoopscoach.game.Ollama.DEEPSEEK_MODELS)
        }
        val dIdx = dModels.indexOfFirst { it.id.equals(lg.ollama.deepseekModel, true) }.coerceAtLeast(0)
        Picker(
            label = if (lg.ollama.autoPickModel) "DeepSeek model (auto)" else "DeepSeek model",
            current = dModels[dIdx].name,
            options = dModels.map { it.name to "${it.tag} — ${it.description}" },
            display = "${if (lg.ollama.autoPickModel) "Auto · " else ""}${dModels[dIdx].name} · ${dModels[dIdx].tag}",
        ) { i -> vm.act {
            it.ollama.autoPickModel = false
            it.ollama.deepseekModel = dModels[i].id
        } }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clickable { showAdvancedSettings = !showAdvancedSettings }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showAdvancedSettings) "▼ Hide advanced access key" else "▶ Advanced access key",
                style = T.label.copy(fontSize = 11.sp),
                color = P.sub,
                modifier = Modifier.weight(1f),
            )
        }
        if (showAdvancedSettings) {
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().background(P.surface2, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("Access key from DeepSeek account", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = lg.ollama.deepseekApiKey,
                    onValueChange = { k -> vm.act { it.ollama.deepseekApiKey = k } },
                    singleLine = true,
                    placeholder = { Text("sk-...", color = P.faint) },
                    visualTransformation = if (showDeepseekKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Text(
                            if (showDeepseekKey) "HIDE" else "SHOW",
                            style = T.label.copy(fontSize = 10.sp),
                            color = P.accent,
                            modifier = Modifier.clickable { showDeepseekKey = !showDeepseekKey }.padding(8.dp),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (testing) "Testing..." else "Test Connection",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !testing && lg.ollama.isDeepseekSignedIn,
                ) {
                    onTesting(true)
                    onTestStatus("Contacting DeepSeek...")
                    scope.launch {
                        val res = com.nh.hoopscoach.game.Ollama.testDeepseekConnection(lg.ollama.deepseekApiKey)
                        onTesting(false)
                        res.onSuccess {
                            onTestSuccess(true)
                            onTestStatus("Connected to DeepSeek successfully!")
                            vm.toast("DeepSeek connected!")
                        }.onFailure { err ->
                            onTestSuccess(false)
                            onTestStatus(err.message ?: "Could not connect to DeepSeek")
                        }
                    }
                }
            }
        }
}

@Composable
fun LocalOllamaProviderPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
    configuring: Boolean = false,
    onConfiguring: (Boolean) -> Unit = {},
    downloadingModel: String? = null,
    onDownloadingModel: (String?) -> Unit = {},
    availableModels: List<String> = emptyList(),
    onAvailableModels: (List<String>) -> Unit = {},
    onShowLogin: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var showSetupGuide by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf("") }

        // Local Ollama
        val isPc = com.nh.hoopscoach.isDesktop
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = if (configuring) "Detecting…" else "Auto-Configure",
                modifier = Modifier.weight(1f),
                enabled = !configuring && downloadingModel == null,
            ) {
                onConfiguring(true)
                onTestStatus("Detecting active Ollama instance...")
                scope.launch {
                    val res = com.nh.hoopscoach.game.Ollama.autoConfigure(lg.ollama.host)
                    onConfiguring(false)
                    res.onSuccess { cfg ->
                        onTestSuccess(true)
                        onTestStatus(cfg.message)
                        onAvailableModels(cfg.models)
                        var chosen = cfg.selectedModel
                        vm.act {
                            it.ollama.enabled = true
                            it.ollama.provider = "ollama"
                            it.ollama.host = cfg.host
                            chosen = if (it.ollama.autoPickModel) {
                                com.nh.hoopscoach.game.Ollama.pickBestModel("ollama", cfg.models)
                            } else cfg.selectedModel
                            it.ollama.model = chosen
                        }
                        vm.toast("Configured: using $chosen")
                    }.onFailure { err ->
                        onTestSuccess(false)
                        onTestStatus(err.message ?: "Could not detect Ollama")
                    }
                }
            }
            if (isPc) {
                SecondaryButton(
                    text = "Start Ollama",
                    enabled = !configuring && downloadingModel == null,
                ) {
                    onConfiguring(true)
                    onTestStatus("Starting Ollama on this PC…")
                    scope.launch {
                        val started = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            com.nh.hoopscoach.tryStartLocalOllama()
                        }
                        if (!started) {
                            onConfiguring(false)
                            onTestSuccess(false)
                            onTestStatus("Ollama wasn't found on this PC. Install it from ollama.com/download, or switch AI provider to Gemini / Groq.")
                            return@launch
                        }
                        kotlinx.coroutines.delay(2500)
                        val res = com.nh.hoopscoach.game.Ollama.autoConfigure(lg.ollama.host)
                        onConfiguring(false)
                        res.onSuccess { cfg ->
                            onTestSuccess(true)
                            onTestStatus(cfg.message)
                            onAvailableModels(cfg.models)
                            vm.act {
                                it.ollama.enabled = true
                                it.ollama.provider = "ollama"
                                it.ollama.host = cfg.host
                                it.ollama.model = cfg.selectedModel
                            }
                            vm.toast("Ollama started & connected!")
                        }.onFailure {
                            onTestSuccess(false)
                            onTestStatus("Ollama is starting up — wait a few seconds and click Auto-Configure again.")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val desktop = com.nh.hoopscoach.isDesktop
        val uri = androidx.compose.ui.platform.LocalUriHandler.current

        // Setup guide toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showSetupGuide = !showSetupGuide }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (showSetupGuide) {
                    if (desktop) "▼ Hide PC Setup Guide" else "▼ Hide Phone Setup Guide"
                } else {
                    if (desktop) "▶ How to run Ollama on Windows / PC" else "▶ How to run Ollama on your phone (Termux)"
                },
                style = T.label.copy(fontSize = 11.sp),
                color = P.accent,
                modifier = Modifier.weight(1f),
            )
        }

        if (showSetupGuide) {
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(8.dp))
                    .border(1.dp, P.faint.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                if (desktop) {
                    Text("Run Ollama on your PC in 3 steps (free & private):", style = T.bodyB, color = P.ink)
                    Spacer(Modifier.height(4.dp))
                    Text("1. Download and install Ollama for Windows from ollama.com (it runs automatically in the system tray).", style = T.small, color = P.sub)
                    Spacer(Modifier.height(6.dp))
                    SecondaryButton("Open ollama.com/download", Modifier.fillMaxWidth()) {
                        runCatching { uri.openUri("https://ollama.com/download") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("2. Pull a model (or click Download on any model below):", style = T.small, color = P.sub)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "ollama pull llama3.2:3b",
                        style = T.small.copy(fontSize = 11.sp),
                        color = P.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(P.surface, RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    SecondaryButton("Copy command", Modifier.fillMaxWidth()) {
                        clipboard.setText(AnnotatedString("ollama pull llama3.2:3b"))
                        vm.toast("Copied! Paste in PowerShell or Command Prompt.")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("3. Click 'Auto-Configure' above to connect automatically.", style = T.small, color = P.sub)
                } else {
                    Text("Run Ollama on your Android device in 3 steps:", style = T.bodyB, color = P.ink)
                    Spacer(Modifier.height(4.dp))
                    Text("1. Install Termux app on your phone (from F-Droid or GitHub).", style = T.small, color = P.sub)
                    Text("2. In Termux, run this command:", style = T.small, color = P.sub)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "pkg install -y ollama && ollama serve",
                        style = T.small.copy(fontSize = 11.sp),
                        color = P.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(P.surface, RoundedCornerShape(4.dp))
                            .padding(6.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    SecondaryButton("Copy Termux command", Modifier.fillMaxWidth()) {
                        clipboard.setText(AnnotatedString("pkg install -y ollama && ollama serve"))
                        vm.toast("Copied to clipboard! Paste in Termux.")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("3. Tap 'Auto-Configure' above or choose a model below to download!", style = T.small, color = P.sub)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(if (desktop) "DOWNLOAD MODEL TO THIS PC" else "DOWNLOAD MODEL TO PHONE", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            if (desktop) "Download a local model directly into Ollama on this computer:"
            else "Download a mobile-optimized model directly into your device's Ollama runtime:",
            style = T.small, color = P.sub,
        )
        Spacer(Modifier.height(8.dp))

        val presets = if (desktop) com.nh.hoopscoach.game.Ollama.DESKTOP_RECOMMENDED_MODELS else com.nh.hoopscoach.game.Ollama.RECOMMENDED_MODELS
        presets.forEach { preset ->
            val isDownloading = downloadingModel == preset.id
            val isInstalled = availableModels.contains(preset.id) || availableModels.any { it.startsWith(preset.id.substringBefore(":")) }
            val isCurrent = lg.ollama.model.equals(preset.id, ignoreCase = true)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .background(if (isCurrent) P.accentSoft else P.surface2, RoundedCornerShape(8.dp))
                    .border(
                        width = if (isCurrent) 1.5.dp else 1.dp,
                        color = if (isCurrent) P.accent else P.faint.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(preset.name, style = T.bodyB, color = P.ink)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                preset.tag,
                                style = T.small.copy(fontSize = 10.sp),
                                color = if (preset.tag.contains("Recommended")) P.good else P.sub,
                            )
                        }
                        Text("${preset.size} · ${preset.description}", style = T.small.copy(fontSize = 11.sp), color = P.sub)
                    }
                    Spacer(Modifier.width(8.dp))

                    if (isDownloading) {
                        Text("DOWNLOADING", style = T.label.copy(fontSize = 10.sp), color = P.accent)
                    } else if (isCurrent) {
                        Text("ACTIVE", style = T.label.copy(fontSize = 11.sp), color = P.good)
                    } else if (isInstalled) {
                        SmallButton("Select") {
                            vm.act {
                                it.ollama.autoPickModel = false
                                it.ollama.model = preset.id
                                it.ollama.enabled = true
                            }
                            vm.toast("Active model: ${preset.name}")
                        }
                    } else {
                        SmallButton(
                            text = "Download",
                            primary = preset.tag.contains("Recommended"),
                            enabled = downloadingModel == null,
                        ) {
                            onDownloadingModel(preset.id)
                            downloadProgress = 0f
                            downloadStatus = "Connecting to Ollama on ${lg.ollama.host}..."
                            scope.launch {
                                val res = com.nh.hoopscoach.game.Ollama.pullModel(lg.ollama.host, preset.id) { status, prog, details ->
                                    downloadProgress = prog
                                    downloadStatus = "$status: $details"
                                }
                                onDownloadingModel(null)
                                res.onSuccess {
                                    vm.act {
                                        it.ollama.autoPickModel = false
                                        it.ollama.model = preset.id
                                        it.ollama.enabled = true
                                    }
                                    onTestStatus("Downloaded ${preset.name} successfully! Model is active.")
                                    onTestSuccess(true)
                                    onAvailableModels((availableModels + preset.id).distinct())
                                    vm.toast("${preset.name} downloaded & active!")
                                }.onFailure { err ->
                                    downloadStatus = "Download failed: ${err.message}"
                                    vm.toast("Download error: ${err.message}")
                                }
                            }
                        }
                    }
                }

                if (isDownloading) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(P.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(downloadProgress.coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .background(P.accent)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(downloadStatus, style = T.small.copy(fontSize = 11.sp), color = P.accent)
                }
            }
        }

        if (downloadingModel == null && downloadStatus.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(downloadStatus, style = T.small.copy(fontSize = 11.sp), color = P.sub)
        }

        Spacer(Modifier.height(14.dp))
        Text("MANUAL CONNECTION SETTINGS", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Host endpoint (http://localhost:11434 on phone, http://10.0.2.2:11434 on emulator)", style = T.small.copy(fontSize = 11.sp), color = P.sub)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = lg.ollama.host,
            onValueChange = { h -> vm.act { it.ollama.host = h } },
            singleLine = true,
            placeholder = { Text("http://localhost:11434", color = P.faint) },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors(),
        )
        Spacer(Modifier.height(8.dp))
        Text("Model name", style = T.small.copy(fontSize = 11.sp), color = P.sub)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = lg.ollama.model,
            onValueChange = { m -> vm.act { it.ollama.model = m } },
            singleLine = true,
            placeholder = { Text("llama3.2:1b", color = P.faint) },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors(),
        )

        Spacer(Modifier.height(10.dp))
        SecondaryButton(if (testing) "Testing..." else "Test Local Ollama Connection", Modifier.fillMaxWidth(), enabled = !testing && !configuring) {
            onTesting(true)
            onTestStatus("Testing connection to ${lg.ollama.host}...")
            scope.launch {
                val res = com.nh.hoopscoach.game.Ollama.testConnection(lg.ollama.host)
                onTesting(false)
                res.onSuccess { models ->
                    onTestSuccess(true)
                    onAvailableModels(models)
                    onTestStatus(
                        if (models.isNotEmpty()) "Connected! Available models: " + models.joinToString(", ")
                        else "Connected! (No models downloaded yet in Ollama)",
                    )
                }.onFailure { err ->
                    onTestSuccess(false)
                    onTestStatus("Connection failed: ${err.message ?: "Could not reach Ollama"}")
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("LOCAL AI SPEED & ACCELERATION", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("Optimize on-device generation speed, CPU threads, and memory allocation for smooth mobile performance.", style = T.small, color = P.sub)
        Spacer(Modifier.height(8.dp))

        val speedKeys = listOf("turbo", "balanced", "quality")
        val speedLabels = listOf("Turbo", "Balanced", "Quality")
        val speedIdx = speedKeys.indexOf(lg.ollama.speedMode).coerceAtLeast(0)
        Segmented(speedLabels, speedIdx, { i -> vm.act { it.ollama.speedMode = speedKeys[i] } }, inset = false)
        Spacer(Modifier.height(4.dp))
        Text(
            when (speedKeys[speedIdx]) {
                "turbo" -> "Fastest (~2–3s) — shorter takes."
                "quality" -> "Detailed (~10s) — richer prose."
                else -> "Standard (~5–7s) — balanced."
            },
            style = T.small.copy(fontSize = 10.sp), color = P.sub,
        )

        // Tip banner if on heavier model
        if (lg.ollama.model.contains("llama3.2:1b") || lg.ollama.model.contains("qwen2.5:0.5b")) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(P.surface2, RoundedCornerShape(8.dp))
                    .border(1.dp, P.gold.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
            ) {
                Text("Want maximum speed?", style = T.bodyB.copy(fontSize = 11.sp), color = P.ink)
                Text("SmolLM2 135M (270MB) and Qwen 2.5 0.5B run up to 4x faster on phones.", style = T.small.copy(fontSize = 10.sp), color = P.sub)
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Use SmolLM2", Modifier.fillMaxWidth()) {
                    vm.act { it.ollama.model = "smollm2:135m"; it.ollama.autoPickModel = false }
                    vm.toast("Active model switched to SmolLM2 135M")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // CPU Threads selector
        Text("CPU Thread Allocation", style = T.bodyB, color = P.ink)
        Text(
            "Performance cores on big.LITTLE CPUs (${if (lg.ollama.numThreads == 0) "Auto: ${com.nh.hoopscoach.game.Ollama.defaultOptimalThreads()} cores" else "${lg.ollama.numThreads} cores"}).",
            style = T.small,
            color = P.sub,
        )
        Spacer(Modifier.height(6.dp))
        val threadOptions = listOf(0 to "Auto", 2 to "2", 4 to "4", 6 to "6")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            threadOptions.forEach { (count, txt) ->
                val sel = lg.ollama.numThreads == count
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) P.accent else P.surface2)
                        .clickable { vm.act { it.ollama.numThreads = count } }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(txt, style = T.small.copy(fontSize = 12.sp), color = if (sel) P.onAccent else P.ink)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Keep warm in RAM
        Text("Keep in RAM between games", style = T.bodyB, color = P.ink)
        Text("Prevents 5-15s cold start reloads from storage.", style = T.small, color = P.sub)
        Spacer(Modifier.height(6.dp))
        val ramOptions = listOf(30 to "30m", 10 to "10m", 5 to "5m")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ramOptions.forEach { (mins, txt) ->
                val sel = lg.ollama.keepAliveMinutes == mins
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) P.accent else P.surface2)
                        .clickable { vm.act { it.ollama.keepAliveMinutes = mins } }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(txt, style = T.small.copy(fontSize = 12.sp), color = if (sel) P.onAccent else P.ink)
                }
            }
        }
}

/**
 * Full AI Dynasty Intelligence settings panel.
 * Kept out of [SettingsScreen]'s LazyColumn item so ART can verify the bytecode.
 */
@Composable
fun AiDynastySettingsPanel(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    onShowGoogleLogin: () -> Unit,
    onShowOpenAiLogin: () -> Unit,
    onShowAnthropicLogin: () -> Unit,
    onShowGroqLogin: () -> Unit,
    onShowDeepseekLogin: () -> Unit,
    onShowOpenRouterLogin: () -> Unit,
    onShowCerebrasLogin: () -> Unit,
    onShowMistralLogin: () -> Unit,
) {
    var testStatus by remember { mutableStateOf("") }
    var testSuccess by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var configuring by remember { mutableStateOf(false) }
    var downloadingModel by remember { mutableStateOf<String?>(null) }
    var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }

Section("AI Dynasty Intelligence")
Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Enable AI Dynasty Intelligence", style = T.bodyB, color = P.ink)
            Text(
                "Dynamic recaps, quotes, and storylines — free & cheap models preferred.",
                style = T.small,
                color = P.sub,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        AppSwitch(lg.ollama.enabled, { on ->
            vm.act {
                it.ollama.enabled = on
                // Only strip known expensive ids once when turning AI on — never overwrite a custom pick later.
                if (on) {
                    if (it.ollama.autoPickModel) com.nh.hoopscoach.game.Ollama.applyAutoPick(it.ollama)
                    else {
                        it.ollama.googleModel = com.nh.hoopscoach.game.Ollama.snapGoogleModel(it.ollama.googleModel)
                        it.ollama.openAiModel = com.nh.hoopscoach.game.Ollama.snapOpenAiModel(it.ollama.openAiModel)
                        it.ollama.anthropicModel = com.nh.hoopscoach.game.Ollama.snapAnthropicModel(it.ollama.anthropicModel)
                        it.ollama.groqModel = com.nh.hoopscoach.game.Ollama.snapGroqModel(it.ollama.groqModel)
                        it.ollama.deepseekModel = com.nh.hoopscoach.game.Ollama.snapDeepseekModel(it.ollama.deepseekModel)
                        it.ollama.openRouterModel = com.nh.hoopscoach.game.Ollama.snapOpenRouterModel(it.ollama.openRouterModel)
                        it.ollama.cerebrasModel = com.nh.hoopscoach.game.Ollama.snapCerebrasModel(it.ollama.cerebrasModel)
                        it.ollama.mistralModel = com.nh.hoopscoach.game.Ollama.snapMistralModel(it.ollama.mistralModel)
                        it.ollama.model = com.nh.hoopscoach.game.Ollama.snapLocalModel(it.ollama.model)
                    }
                }
            }
        })
    }

    if (lg.ollama.enabled) {
        Spacer(Modifier.height(14.dp))
        val allProviders = listOf(
            Triple("ollama", "Local (Ollama)", "Ollama on your PC — free, private, no account needed."),
            Triple("nano", "Gemini Nano", "On this phone through AICore (Pixel 9+): private, free, no key."),
            Triple("google", "Gemini", "Free Gemini flash models in the cloud."),
            Triple("openai", "ChatGPT", "Cheap ChatGPT models (mini / 3.5)."),
            Triple("anthropic", "Claude", "Anthropic Claude — Haiku cheap, Sonnet richer."),
            Triple("groq", "Groq", "Groq free-tier Llama / Gemma — very fast."),
            Triple("deepseek", "DeepSeek", "DeepSeek — cheap cloud chat for dynasty copy."),
            Triple("openrouter", "OpenRouter", "OpenRouter free (:free) Llama / Gemma / Mistral / Qwen."),
            Triple("cerebras", "Cerebras", "Cerebras free-tier ultra-fast Llama."),
            Triple("mistral", "Mistral", "Mistral free-tier Small / Nemo / Ministral."),
        ).filter { (id, _, _) ->
            id != "nano" || !com.nh.hoopscoach.isDesktop || lg.ollama.provider.equals("nano", true)
        }
        val providers = allProviders.map { it.first }
        val providerLabels = allProviders.map { it.second }
        val providerBlurbs = allProviders.map { it.third }
        val providerIdx = providers.indexOfFirst { it.equals(lg.ollama.provider, true) }.coerceAtLeast(0)
        Picker(
            label = "AI provider",
            current = providerLabels[providerIdx],
            options = providerLabels.zip(providerBlurbs),
            display = providerLabels[providerIdx],
        ) { i ->
            vm.act {
                it.ollama.provider = providers[i]
                if (it.ollama.autoPickModel) com.nh.hoopscoach.game.Ollama.applyAutoPick(it.ollama)
            }
            testStatus = ""
        }
        Spacer(Modifier.height(6.dp))
        Text(providerBlurbs[providerIdx], style = T.small, color = P.sub)
        // One batched call a week instead of nightly story desks (always that way on Gemini Nano).
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Weekly batch", style = T.bodyB, color = P.ink)
                Text(
                    if (lg.ollama.provider.equals("nano", true)) "On for Gemini Nano: the week's news is written in one request (the Hoops Dispatch) instead of a story desk every night. Dialogue is still written as it happens."
                    else "Write the week's news in one request (the Hoops Dispatch) instead of a story desk every night. Fewer calls, fewer rate limits.",
                    style = T.small, color = P.sub,
                )
            }
            Spacer(Modifier.width(8.dp))
            AppSwitch(lg.ollama.weeklyBatch || lg.ollama.provider.equals("nano", true), { on -> vm.act { it.ollama.weeklyBatch = on } },
                enabled = !lg.ollama.provider.equals("nano", true))
        }
        // Another provider for articles, Gemini Nano on the phone for dialogue.
        if (!lg.ollama.provider.equals("nano", true) && com.nh.hoopscoach.game.OnDeviceAi.supported) {
            Spacer(Modifier.height(12.dp))
            NanoDialogueRow(vm, lg, scope)
        }

        Spacer(Modifier.height(12.dp))
        if (!lg.ollama.provider.equals("nano", true)) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Auto-pick model", style = T.bodyB, color = P.ink)
                Text(
                    "Picks a free/cheap text model and verifies it works. Skips ids that fail for your key.",
                    style = T.small,
                    color = P.sub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            AppSwitch(lg.ollama.autoPickModel, { on ->
                vm.act { l ->
                    l.ollama.autoPickModel = on
                    if (on) {
                        com.nh.hoopscoach.game.Ollama.applyAutoPick(l.ollama)
                        com.nh.hoopscoach.game.Ollama.Cache.clear()
                    }
                }
            })
        }

        Spacer(Modifier.height(14.dp))

        AiProviderConfigSection(
            vm = vm,
            lg = lg,
            scope = scope,
            testing = testing,
            onTesting = { testing = it },
            testStatus = testStatus,
            onTestStatus = { testStatus = it },
            testSuccess = testSuccess,
            onTestSuccess = { testSuccess = it },
            configuring = configuring,
            onConfiguring = { configuring = it },
            downloadingModel = downloadingModel,
            onDownloadingModel = { downloadingModel = it },
            availableModels = availableModels,
            onAvailableModels = { availableModels = it },
            onShowGoogleLogin = { onShowGoogleLogin() },
            onShowOpenAiLogin = { onShowOpenAiLogin() },
            onShowAnthropicLogin = { onShowAnthropicLogin() },
            onShowGroqLogin = { onShowGroqLogin() },
            onShowDeepseekLogin = { onShowDeepseekLogin() },
            onShowOpenRouterLogin = { onShowOpenRouterLogin() },
            onShowCerebrasLogin = { onShowCerebrasLogin() },
            onShowMistralLogin = { onShowMistralLogin() },
        )

        if (testStatus.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (testSuccess) P.good.copy(alpha = 0.12f) else P.bad.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .border(1.dp, if (testSuccess) P.good.copy(alpha = 0.4f) else P.bad.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(testStatus, style = T.small, color = if (testSuccess) P.good else P.bad)
            }
        }

        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        AiDiagnosticsPanel(
            config = lg.ollama,
            embedded = true,
            onAutoPickChanged = { on -> vm.act { l ->
                l.ollama.autoPickModel = on
                if (on) {
                    com.nh.hoopscoach.game.Ollama.applyAutoPick(l.ollama)
                    com.nh.hoopscoach.game.Ollama.Cache.clear()
                }
            } },
        ) { model -> vm.act { l ->
            when (l.ollama.provider.lowercase()) {
                "google" -> l.ollama.googleModel = model
                "openai" -> l.ollama.openAiModel = model
                "anthropic" -> l.ollama.anthropicModel = model
                            "groq" -> l.ollama.groqModel = model
                            "deepseek" -> l.ollama.deepseekModel = model
                            "openrouter" -> l.ollama.openRouterModel = model
                            "cerebras" -> l.ollama.cerebrasModel = model
                            "mistral" -> l.ollama.mistralModel = model
                            else -> l.ollama.model = model
                        }
            com.nh.hoopscoach.game.Ollama.Cache.clear()
        } }

        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Auto-generate major stories", style = T.bodyB, color = P.ink)
                Text(
                    "Automatically generate recaps using ${lg.ollama.providerDisplayName}.",
                    style = T.small,
                    color = P.sub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            AppSwitch(lg.ollama.autoGenerate, { on -> vm.act { it.ollama.autoGenerate = on } })
        }

        Spacer(Modifier.height(10.dp))

        // Response Caching
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Instant Response Cache", style = T.bodyB, color = P.ink)
                Text("Cache results for 0ms instant reload and zero wasted API quota on revisiting games & scouting.", style = T.small, color = P.sub)
            }
            AppSwitch(lg.ollama.cacheResponses, { on -> vm.act { it.ollama.cacheResponses = on } })
        }

        if (lg.ollama.cacheResponses) {
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Clear cache (${com.nh.hoopscoach.game.Ollama.Cache.size()} items)",
                    style = T.small.copy(fontSize = 10.sp),
                    color = P.accent,
                    modifier = Modifier.clickable {
                        com.nh.hoopscoach.game.Ollama.Cache.clear()
                        vm.toast("AI response cache cleared")
                    },
                )
            }
        }

        AiNarrativeControls(
            vm = vm,
            lg = lg,
            scope = scope,
            testing = testing,
            onTesting = { testing = it },
            onTestStatus = { testStatus = it },
            onTestSuccess = { testSuccess = it },
        )
    }
}
}

@Composable
fun AiNarrativeControls(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
) {
    AiNarrativeControlsA(vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess)
    AiNarrativeControlsB(vm, lg, scope, testing, onTesting, onTestStatus, onTestSuccess)
}

@Composable
fun AiNarrativeControlsA(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
) {
        val cfg = lg.ollama
        val showEta = cfg.showAiWriteEta
        Spacer(Modifier.height(14.dp))
        Text("FINE NARRATIVE CONTROLS", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        Text("The AI controls fine narrative details, quotes, and reactions. Game simulation stats, box scores, records, and ratings are strictly computed by the engine and never modified by AI.", style = T.small, color = P.good)
        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show write-time estimates", style = T.bodyB, color = P.ink)
                Text(
                    "Show how long each AI writing desk usually takes with ${cfg.providerDisplayName}.",
                    style = T.small,
                    color = P.sub,
                )
            }
            AppSwitch(showEta, { on -> vm.act { it.ollama.showAiWriteEta = on } })
        }
        if (showEta) {
            Spacer(Modifier.height(6.dp))
            Text(
                AiWriteEta.totalLabel(
                    cfg,
                    listOf(
                        AiWriteEta.Desk(cfg.pressConference, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.playerInterviews, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.socialFeed, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.gameRecaps, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.sportsJournalism, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.livingCoachingCareers, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.historicMoments, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.playerStorylines, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.draftUniverse, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.tradeRumors, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.scoutingKeys, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.draftScouting, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.injuryReports, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.awardCeremonies, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.halftimeSpeeches, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.playerDevelopment, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.playerPersonalities, AiWriteSize.HEAVY),
                        AiWriteEta.Desk(cfg.championshipCelebrations, AiWriteSize.LONG),
                        AiWriteEta.Desk(!lg.pro && cfg.recruitingPitches, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.pregameRivalries, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.historicalRivalries, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.universityDevelopment, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.mediaEcosystem, AiWriteSize.HEAVY),
                        AiWriteEta.Desk(cfg.freeAgencyBuzz, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.seasonPreviews, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.rivalryWriting, AiWriteSize.SHORT),
                        AiWriteEta.Desk(cfg.bigMoments, AiWriteSize.LONG),
                        AiWriteEta.Desk(cfg.profiles, AiWriteSize.MEDIUM),
                        AiWriteEta.Desk(cfg.draftWriting, AiWriteSize.MEDIUM),
                    ),
                ),
                style = T.small.copy(fontSize = 11.sp),
                color = P.accent,
            )
            Text(
                "Estimates assume one desk at a time. Cached reloads are instant.",
                style = T.small.copy(fontSize = 10.sp),
                color = P.sub,
            )
        }
        Spacer(Modifier.height(10.dp))

        AiWriteOptionRow("Postgame press conferences", "AI writes contextual podium questions & player quotes.", cfg.pressConference, { on -> vm.act { it.ollama.pressConference = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("AI player interviews", "After games, players answer in character — personality, performance, confidence, and coach bond.", cfg.playerInterviews, { on -> vm.act { it.ollama.playerInterviews = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("Social media hot takes", "AI generates analyst, fan, and hater takes on your feed.", cfg.socialFeed, { on -> vm.act { it.ollama.socialFeed = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("Beat writer recaps & coach quotes", "AI writes game reports and postgame locker room quotes.", cfg.gameRecaps, { on -> vm.act { it.ollama.gameRecaps = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI sports journalism desk", "Headlines, hot takes, rankings debates, and recruiting/trade rumors from real results.", cfg.sportsJournalism, { on -> vm.act { it.ollama.sportsJournalism = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI living coaching careers", "Reputations, hot seats, job offers, coaching rivalries, and multi-school legacies from real results.", cfg.livingCoachingCareers, { on -> vm.act { it.ollama.livingCoachingCareers = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI court storms & historic moments", "Upsets, buzzer-beaters, rivalry wins, championships, and heartbreaking exits from real games.", cfg.historicMoments, { on -> vm.act { it.ollama.historicMoments = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("AI player storylines", "Bench-to-star leaps, blue-chip heat checks, and walk-on heroes from real production.", cfg.playerStorylines, { on -> vm.act { it.ollama.playerStorylines = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI NBA draft universe", "Prospect stock, workout profiles, draft-night surprises, and former players' pro careers.", cfg.draftUniverse, { on -> vm.act { it.ollama.draftUniverse = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("Trade deadline rumors & grades", "AI writes insider scoops and grades completed trades.", cfg.tradeRumors, { on -> vm.act { it.ollama.tradeRumors = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("Tactical pregame scouting keys", "AI writes keys to victory based on opponent matchups.", cfg.scoutingKeys, { on -> vm.act { it.ollama.scoutingKeys = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("Draft prospect scouting & pro comparisons", "AI scouts draft prospects with player grades and pro comparisons.", cfg.draftScouting, { on -> vm.act { it.ollama.draftScouting = on } }, showEta, cfg, AiWriteSize.LONG)
}

@Composable
fun AiNarrativeControlsB(
    vm: GameViewModel,
    lg: League,
    scope: CoroutineScope,
    testing: Boolean,
    onTesting: (Boolean) -> Unit,
    onTestStatus: (String) -> Unit,
    onTestSuccess: (Boolean) -> Unit,
) {
        val cfg = lg.ollama
        val showEta = cfg.showAiWriteEta
        AiWriteOptionRow("Injury medical outlooks & recovery", "AI medical staff evaluates injury severity and next-man-up tactical outlooks.", cfg.injuryReports, { on -> vm.act { it.ollama.injuryReports = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("Award ceremony speeches & tributes", "AI writes acceptance speeches and columnist tributes for major award winners.", cfg.awardCeremonies, { on -> vm.act { it.ollama.awardCeremonies = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("Halftime locker room speeches", "AI delivers locker room addresses and second-half tactical adjustments.", cfg.halftimeSpeeches, { on -> vm.act { it.ollama.halftimeSpeeches = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("Training camp player progression", "AI breaks down camp standouts and season team projections.", cfg.playerDevelopment, { on -> vm.act { it.ollama.playerDevelopment = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("AI player personalities", "Confident scorers hunt tough shots; unselfish players kick to open teammates. AI assigns styles + scout notes.", cfg.playerPersonalities, { on -> vm.act { it.ollama.playerPersonalities = on } }, showEta, cfg, AiWriteSize.HEAVY)
        if (cfg.playerPersonalities) {
            SecondaryButton(
                if (testing) "Assigning personalities…" else "Assign AI personalities to my roster" +
                    if (showEta) "  ·  ${AiWriteEta.chip(cfg, AiWriteSize.HEAVY)}" else "",
                Modifier.fillMaxWidth(),
                enabled = !testing && cfg.enabled,
            ) {
                onTesting(true)
                onTestStatus("Scouting on-court personalities…")
                scope.launch {
                    val roster = lg.rosterOf(lg.user)
                    val res = com.nh.hoopscoach.game.Ollama.assignPlayerPersonalities(lg.ollama, lg, roster)
                    onTesting(false)
                    res.onSuccess { pass ->
                        onTestSuccess(true)
                        onTestStatus(pass.detail)
                        vm.toast(pass.detail)
                        vm.act { } // bump save / redraw
                    }.onFailure { err ->
                        onTestSuccess(false)
                        onTestStatus(err.message ?: "Personality assign failed")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        AiWriteOptionRow("Championship celebrations & Finals MVP", "AI writes champagne celebrations, trophy ceremonies, and Finals MVP speeches.", cfg.championshipCelebrations, { on -> vm.act { it.ollama.championshipCelebrations = on } }, showEta, cfg, AiWriteSize.LONG)
        if (!lg.pro) {
            AiWriteOptionRow("College recruiting pitch letters", "AI drafts custom coach pitch letters targeting recruits' specific priorities.", cfg.recruitingPitches, { on -> vm.act { it.ollama.recruitingPitches = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        }
        AiWriteOptionRow("Season preview magazine", "AI writes the editor's letter, the storylines and your team report in the college and NBA previews, from each team's offseason.", cfg.seasonPreviews, { on -> vm.act { it.ollama.seasonPreviews = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("The Rivalry", "AI writes your rival's trash talk and the state of every rivalry.", cfg.rivalryWriting, { on -> vm.act { it.ollama.rivalryWriting = on } }, showEta, cfg, AiWriteSize.SHORT)
        AiWriteOptionRow("Big moments", "AI writes retirement letters, title parades, ring nights, awards nights, the Hall of Fame and \"Who won the rivalry?\".", cfg.bigMoments, { on -> vm.act { it.ollama.bigMoments = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("Player and team pages", "AI writes scouting bios on player cards, team identity on team pages, and your career story.", cfg.profiles, { on -> vm.act { it.ollama.profiles = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("Draft and combine", "AI writes Draft Night pick analysis and grades, and combine write-ups.", cfg.draftWriting, { on -> vm.act { it.ollama.draftWriting = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("Pregame rivalry previews & bad blood", "AI writes high-stakes pregame buildup and bulletin-board quotes.", cfg.pregameRivalries, { on -> vm.act { it.ollama.pregameRivalries = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        AiWriteOptionRow("AI historical rivalries", "Programs, coaches, players, and fans accumulate history — including rivalries that emerge from the schedule.", cfg.historicalRivalries, { on -> vm.act { it.ollama.historicalRivalries = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI university development", "Arenas, training centers, recruiting infrastructure, and national brand — from real budgets and upgrades.", cfg.universityDevelopment, { on -> vm.act { it.ollama.universityDevelopment = on } }, showEta, cfg, AiWriteSize.LONG)
        AiWriteOptionRow("AI living media ecosystem", "Breaking news, analyst debates, fan arguments, recruiting rumors, coach barbs, player social posts, and poll reactions — from real events.", cfg.mediaEcosystem, { on -> vm.act { it.ollama.mediaEcosystem = on } }, showEta, cfg, AiWriteSize.HEAVY)
        AiWriteOptionRow("Free agency rumors & contract demands", "AI writes insider scoops on expiring contracts and max contract pursuits.", cfg.freeAgencyBuzz, { on -> vm.act { it.ollama.freeAgencyBuzz = on } }, showEta, cfg, AiWriteSize.MEDIUM)
        Spacer(Modifier.height(4.dp))
        Text("DEFAULT BEAT WRITER ANGLE", style = T.label.copy(fontSize = 10.sp), color = P.accent)
        Spacer(Modifier.height(4.dp))
        val angleOptions = listOf("balanced" to "Balanced", "tactical" to "Tactical", "beat" to "Beat", "skeptic" to "Skeptic", "dual" to "Dual")
        val curAngleIdx = angleOptions.indexOfFirst { it.first == cfg.defaultStoryAngle }.coerceAtLeast(0)
        Segmented(angleOptions.map { it.second }, curAngleIdx, { idx ->
            vm.act { it.ollama.defaultStoryAngle = angleOptions[idx].first }
        }, scroll = true, inset = false)
}

