package com.mivqo.ai

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

private data class ChatMessage(val fromUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {
    private val localModel: LocalModelRuntime by lazy { LlamaCppRuntime() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("mivqo_chat", Context.MODE_PRIVATE)
        val initial = prefs.getString("messages", null)
        setContent {
            var online by remember { mutableStateOf(hasInternet()) }
            var draft by remember { mutableStateOf("") }
            val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) draft = spoken
            }
            val modelManager = remember { ModelDownloadManager(this@MainActivity) }
            val persistentStorage = remember { PersistentModelStorage(this@MainActivity) }
            var persistentFolderChosen by remember { mutableStateOf(persistentStorage.savedTreeUri() != null) }
            var persistNextDownload by remember { mutableStateOf(false) }
            val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                if (uri != null) {
                    runCatching { persistentStorage.rememberFolder(uri) }
                    persistentFolderChosen = persistentStorage.savedTreeUri() != null
                    lifecycleScope.launch {
                        val modelFile = modelManager.modelFile()
                        if (!modelFile.exists() || modelFile.length() <= 0L) {
                            persistentStorage.restoreToApp(modelFile)
                        }
                    }
                }
            }
            var busy by remember { mutableStateOf(false) }
            var voiceReplyEnabled by remember { mutableStateOf(true) }
            var offlineMalayalamVoiceReady by remember { mutableStateOf(false) }
            val ttsEngine = remember { mutableStateOf<TextToSpeech?>(null) }
            DisposableEffect(Unit) {
                val engine = TextToSpeech(this@MainActivity) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val localVoice = ttsEngine.value?.voices?.firstOrNull { it.locale.language == "ml" && !it.isNetworkConnectionRequired }
                        if (localVoice != null) {
                            ttsEngine.value?.voice = localVoice
                            offlineMalayalamVoiceReady = true
                        }
                    }
                }
                ttsEngine.value = engine
                onDispose { engine.stop(); engine.shutdown(); ttsEngine.value = null; offlineMalayalamVoiceReady = false }
            }
            var modelReady by remember { mutableStateOf(false) }
            var modelLoading by remember { mutableStateOf(false) }
            val modelManager = remember { ModelDownloadManager(this@MainActivity) }
            var modelStatus by remember { mutableStateOf(modelManager.currentStatus()) }
            LaunchedEffect(Unit) {
                while (true) {
                    modelStatus = modelManager.currentStatus()
                    delay(1000)
                }
            }

            // Keep completed downloads in the user-selected folder as a second copy.
            LaunchedEffect(modelStatus.state, persistentFolderChosen, persistNextDownload) {
                if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE &&
                    persistentFolderChosen && persistNextDownload) {
                    persistentStorage.syncFromApp(modelManager.modelFile())
                    persistNextDownload = false
                }
            }

            // A completed model file is loaded automatically, including after an app restart.
            LaunchedEffect(modelStatus.state) {
                if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE && !modelReady && !modelLoading) {
                    modelLoading = true
                    val loaded = runCatching {
                        localModel.load(modelManager.modelFile().absolutePath)
                    }.getOrDefault(false)
                    modelReady = loaded
                    modelLoading = false
                }
            }
            val messages = remember {
                mutableStateListOf<ChatMessage>().apply {
                    if (initial.isNullOrBlank()) {
                        add(ChatMessage(false, "നമസ്കാരം! ഞാൻ MIVQO AI ആണ്. Online, Offline സൗകര്യങ്ങൾ ഒരേ ആപ്പിൽ ഒരുക്കുകയാണ്."))
                    } else {
                        initial.split("\\n---\\n").forEach { line ->
                            val user = line.startsWith("U:")
                            add(ChatMessage(user, line.removePrefix("U:").removePrefix("A:")))
                        }
                    }
                }
            }
            DisposableEffect(Unit) {
                val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) { online = hasInternet() }
                    override fun onLost(network: Network) { online = hasInternet() }
                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    }
                }
                manager.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), callback)
                onDispose { runCatching { manager.unregisterNetworkCallback(callback) } }
            }

            val chatListState = rememberLazyListState()
            var showModelPanel by remember { mutableStateOf(false) }
            var menuExpanded by remember { mutableStateOf(false) }

            LaunchedEffect(messages.size, busy) {
                if (messages.isNotEmpty()) {
                    chatListState.animateScrollToItem(messages.lastIndex)
                }
            }

            val sendMessage: () -> Unit = {
                val question = draft.trim()
                if (question.isNotBlank() && !busy) {
                    draft = ""
                    messages.add(ChatMessage(true, question))
                    persist(messages, prefs)
                    busy = true
                    lifecycleScope.launch {
                        try {
                            val response = try {
                                LocalCommandHandler.handle(this@MainActivity, question) ?: if (modelReady && localModel.isReady) {
                                    localModel.generate(question).ifBlank {
                                        "Offline AI-യ്ക്ക് മറുപടി സൃഷ്ടിക്കാനായില്ല. വീണ്ടും ചോദിക്കൂ."
                                    }
                                } else {
                                    "Offline AI ഇപ്പോൾ തയ്യാറല്ല. Model status പരിശോധിച്ച് വീണ്ടും ശ്രമിക്കൂ."
                                }
                            } catch (error: Exception) {
                                "മറുപടി തയ്യാറാക്കുമ്പോൾ പിശക്: ${error.message ?: error.javaClass.simpleName}"
                            }
                            messages.add(ChatMessage(false, response))
                            persist(messages, prefs)
                            if (voiceReplyEnabled && offlineMalayalamVoiceReady) {
                                ttsEngine.value?.speak(response, TextToSpeech.QUEUE_FLUSH, null, "mivqo_reply")
                            }
                        } finally {
                            busy = false
                        }
                    }
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF6EE7B7),
                background = Color(0xFF0B1020),
                surface = Color(0xFF151F30),
                onSurface = Color(0xFFECECEC)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1020)) {
                    Column(Modifier.fillMaxSize()) {
                        // ChatGPT-inspired compact top bar.
                        Row(
                            modifier = Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("MIVQO AI", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        modelReady -> if (online) "Offline model ready • Internet available" else "Offline model ready"
                                        modelLoading -> "Loading offline model…"
                                        modelStatus.state == ModelDownloadManager.Status.State.COMPLETE -> "Model downloaded • not loaded"
                                        else -> "Offline model not ready"
                                    },
                                    color = if (modelReady) Color(0xFF9BE7B0) else Color(0xFFFFC078),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            IconButton(onClick = { showModelPanel = !showModelPanel }) {
                                Icon(Icons.Default.Settings, contentDescription = "Model settings", tint = Color.White)
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Color.White)
                                }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Personal Manager") },
                                        leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            startActivity(Intent(this@MainActivity, PersonalManagerActivity::class.java))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (voiceReplyEnabled) "Voice reply: On" else "Voice reply: Off") },
                                        onClick = { voiceReplyEnabled = !voiceReplyEnabled; menuExpanded = false }
                                    )
                                }
                            }
                        }

                        if (showModelPanel) {
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF172235))
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text("Offline AI Model", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        when (modelStatus.state) {
                                            ModelDownloadManager.Status.State.NOT_DOWNLOADED -> "Qwen 2.5 1.5B • ഏകദേശം 1.12 GB"
                                            ModelDownloadManager.Status.State.QUEUED -> "ഡൗൺലോഡ് ക്യൂവിലാണ്"
                                            ModelDownloadManager.Status.State.DOWNLOADING -> "ഡൗൺലോഡ്: ${modelStatus.progressPercent}%"
                                            ModelDownloadManager.Status.State.PAUSED -> "ഡൗൺലോഡ് താൽക്കാലികമായി നിർത്തി"
                                            ModelDownloadManager.Status.State.COMPLETE -> if (modelReady) "മോഡൽ ലോഡ് ചെയ്തിട്ടുണ്ട്" else "ഡൗൺലോഡ് പൂർത്തിയായി"
                                            ModelDownloadManager.Status.State.FAILED -> "ഡൗൺലോഡ് പരാജയപ്പെട്ടു"
                                        },
                                        color = Color(0xFFCCCCCC),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (modelStatus.state == ModelDownloadManager.Status.State.DOWNLOADING ||
                                        modelStatus.state == ModelDownloadManager.Status.State.QUEUED ||
                                        modelStatus.state == ModelDownloadManager.Status.State.PAUSED) {
                                        LinearProgressIndicator(
                                            progress = { modelStatus.progressPercent / 100f },
                                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                        )
                                    }
                                    Text(
                                        if (persistentFolderChosen) "പുതിയ മോഡൽ സ്ഥിരം ഫോൾഡറിലും സൂക്ഷിക്കും" else "പുതിയ മോഡൽ നിലനിർത്താൻ സ്ഥിരം ഫോൾഡർ തിരഞ്ഞെടുക്കുക",
                                        color = Color(0xFF9BE7B0),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { folderPicker.launch(null) }) {
                                            Text(if (persistentFolderChosen) "Change folder" else "Choose permanent folder")
                                        }
                                        if (modelStatus.state != ModelDownloadManager.Status.State.COMPLETE) {
                                            TextButton(
                                                enabled = online && modelStatus.state !in listOf(
                                                    ModelDownloadManager.Status.State.QUEUED,
                                                    ModelDownloadManager.Status.State.DOWNLOADING
                                                ),
                                                onClick = {
                                                    persistNextDownload = true
                                                    modelManager.startDownload()
                                                    modelStatus = modelManager.currentStatus()
                                                }
                                            ) { Text("Download model") }
                                        }
                                        if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE && !modelReady) {
                                            TextButton(
                                                enabled = !modelLoading,
                                                onClick = {
                                                    modelLoading = true
                                                    lifecycleScope.launch {
                                                        val loaded = runCatching {
                                                            localModel.load(modelManager.modelFile().absolutePath)
                                                        }.getOrDefault(false)
                                                        modelReady = loaded
                                                        modelLoading = false
                                                    }
                                                }
                                            ) { Text(if (modelLoading) "Loading…" else "Load offline AI") }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        TextButton(onClick = { showModelPanel = false }) { Text("Close") }
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(messages) { msg ->
                                if (msg.fromUser) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        Surface(
                                            color = Color(0xFF172235),
                                            shape = RoundedCornerShape(22.dp),
                                            modifier = Modifier.widthIn(max = 310.dp)
                                        ) {
                                            Text(msg.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = Color.White)
                                        }
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                        Surface(
                                            color = Color(0xFF34D399),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("M", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            msg.text,
                                            modifier = Modifier.weight(1f).padding(top = 3.dp),
                                            color = Color(0xFFECECEC),
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                }
                            }
                            if (busy) {
                                item {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color(0xFF34D399),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("MIVQO AI ചിന്തിക്കുന്നു…", color = Color(0xFF9AAAC0), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        // Rounded ChatGPT-style message composer.
                        Surface(
                            color = Color(0xFF172235),
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = draft,
                                    onValueChange = { draft = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text("MIVQO AI-യോട് ചോദിക്കൂ…", color = Color(0xFF9AAAC0)) },
                                    maxLines = 5,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        cursorColor = Color(0xFF34D399),
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent
                                    )
                                )
                                IconButton(
                                    enabled = !busy,
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ml-IN")
                                            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "മലയാളത്തിൽ സംസാരിക്കൂ")
                                        }
                                        runCatching { voiceLauncher.launch(intent) }
                                    }
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Speak", tint = Color(0xFFDDDDDD))
                                }
                                IconButton(
                                    enabled = draft.isNotBlank() && !busy,
                                    onClick = sendMessage,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Surface(
                                        color = if (draft.isNotBlank() && !busy) Color(0xFF34D399) else Color(0xFF555555),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            "MIVQO AI പിശകുകൾ വരാം. പ്രധാനപ്പെട്ട വിവരങ്ങൾ പരിശോധിക്കുക.",
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            color = Color(0xFF888888),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    private fun hasInternet(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun persist(messages: List<ChatMessage>, prefs: android.content.SharedPreferences) {
        val encoded = messages.joinToString("\\n---\\n") { (if (it.fromUser) "U:" else "A:") + it.text }
        prefs.edit().putString("messages", encoded).apply()
    }
}
