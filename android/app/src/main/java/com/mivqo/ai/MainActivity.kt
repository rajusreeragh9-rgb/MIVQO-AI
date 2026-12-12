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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9BE7B0),
                background = Color(0xFF0D1310),
                surface = Color(0xFF142019)
            )) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("MIVQO AI", style = MaterialTheme.typography.titleLarge, color = Color(0xFFB9F4C8))
                                Text(if (modelReady) (if (online) "LOCAL AI READY • INTERNET AVAILABLE" else "OFFLINE AI READY • NO INTERNET") else if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE) "MODEL DOWNLOADED • LOADING / RETRY AVAILABLE" else if (online) "INTERNET CONNECTED • ONLINE AI NOT CONFIGURED" else "OFFLINE • DOWNLOAD LOCAL MODEL", style = MaterialTheme.typography.labelSmall, color = if (modelReady) Color(0xFF8BD6A2) else Color(0xFFFFC078))
                            }
                            Button(onClick = { startActivity(Intent(this@MainActivity, PersonalManagerActivity::class.java)) }) {
                                Text("Personal Manager")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF18251D))) {
                            Text(
                                if (modelReady && !online) "ഇന്റർനെറ്റ് ഇല്ലെങ്കിലും Offline AI ഉപയോഗിച്ച് മറുപടി ലഭിക്കും." else if (modelReady && online) "ഇന്റർനെറ്റ് ലഭ്യമാണ്. ഇപ്പോൾ Local AI ഉപയോഗിച്ച് മറുപടി നൽകുന്നു; Cloud AI connection ഇനിയും ചേർത്തിട്ടില്ല." else if (online) "ഇന്റർനെറ്റ് ലഭ്യമാണ്. Offline Model ലോഡ് ചെയ്താൽ നെറ്റ് ഇല്ലാതെയും ചാറ്റ് തുടരാം. Cloud AI connection ഇനിയും ചേർത്തിട്ടില്ല." else "ഇന്റർനെറ്റ് ഇല്ല. Offline Model ഡൗൺലോഡ് ചെയ്ത് ലോഡ് ചെയ്താൽ മാത്രമേ AI മറുപടി ലഭിക്കൂ.",
                                modifier = Modifier.padding(12.dp),
                                color = Color(0xFFD4E5D8),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF18251D))) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("Offline AI Model", color = Color(0xFFB9F4C8), style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    when (modelStatus.state) {
                                        ModelDownloadManager.Status.State.NOT_DOWNLOADED -> "Qwen 1.5B • ഏകദേശം 1.12 GB • Wi-Fi അല്ലെങ്കിൽ Mobile Data വഴി ഡൗൺലോഡ് ചെയ്യാം."
                                        ModelDownloadManager.Status.State.QUEUED -> "ഡൗൺലോഡ് ക്യൂവിലാണ്. ഇന്റർനെറ്റ് കണക്ഷൻ ലഭിക്കുമ്പോൾ തുടങ്ങും."
                                        ModelDownloadManager.Status.State.DOWNLOADING -> "ഡൗൺലോഡ് നടക്കുന്നു: ${modelStatus.progressPercent}%"
                                        ModelDownloadManager.Status.State.PAUSED -> "ഡൗൺലോഡ് താൽക്കാലികമായി നിർത്തിയിരിക്കുന്നു."
                                        ModelDownloadManager.Status.State.COMPLETE -> "Model ഫയൽ ഡൗൺലോഡ് പൂർത്തിയായി. Load Offline AI അമർത്തി പ്രവർത്തിപ്പിക്കുക."
                                        ModelDownloadManager.Status.State.FAILED -> "ഡൗൺലോഡ് പരാജയപ്പെട്ടു. വീണ്ടും ശ്രമിക്കാം."
                                    },
                                    color = Color(0xFFD4E5D8), style = MaterialTheme.typography.bodySmall
                                )
                                if (modelStatus.state == ModelDownloadManager.Status.State.DOWNLOADING ||
                                    modelStatus.state == ModelDownloadManager.Status.State.QUEUED ||
                                    modelStatus.state == ModelDownloadManager.Status.State.PAUSED) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { modelStatus.progressPercent / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        modelManager.startDownload()
                                        modelStatus = modelManager.currentStatus()
                                    },
                                    enabled = online && modelStatus.state !in listOf(
                                        ModelDownloadManager.Status.State.QUEUED,
                                        ModelDownloadManager.Status.State.DOWNLOADING,
                                        ModelDownloadManager.Status.State.COMPLETE
                                    )
                                ) {
                                    Text(if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE) "Model Downloaded" else "Download Model (Wi-Fi / Mobile Data)")
                                }
                                if (modelStatus.state == ModelDownloadManager.Status.State.COMPLETE && !modelReady) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        if (modelLoading) "Offline AI ലോഡ് ചെയ്യുന്നു…" else "Offline AI ലോഡ് ആയില്ലെങ്കിൽ വീണ്ടും ശ്രമിക്കാം.",
                                        color = Color(0xFFFFC078),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    OutlinedButton(
                                        enabled = !modelLoading,
                                        onClick = {
                                            modelLoading = true
                                            lifecycleScope.launch {
                                                val loaded = runCatching { localModel.load(modelManager.modelFile().absolutePath) }.getOrDefault(false)
                                                modelReady = loaded
                                                modelLoading = false
                                            }
                                        }
                                    ) { Text(if (modelLoading) "Loading…" else "Retry Load Offline AI") }
                                }
                                if (modelReady) {
                                    Text("Offline AI is loaded in memory.", color = Color(0xFF9BE7B0), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(messages) { msg ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start) {
                                    Surface(
                                        color = if (msg.fromUser) Color(0xFF245B38) else Color(0xFF1B2921),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.widthIn(max = 310.dp)
                                    ) { Text(msg.text, modifier = Modifier.padding(12.dp), color = Color.White) }
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = draft, onValueChange = { draft = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("മലയാളത്തിലോ Manglish-ലോ ചോദിക്കൂ…") },
                                maxLines = 4
                            )
                            Spacer(Modifier.width(4.dp))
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
                            ) { Icon(Icons.Default.Mic, contentDescription = "Speak", tint = Color(0xFF9BE7B0)) }
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                enabled = draft.isNotBlank() && !busy,
                                onClick = {
                                    val question = draft.trim()
                                    draft = ""
                                    messages.add(ChatMessage(true, question))
                                    persist(messages, prefs)
                                    busy = true
                                    lifecycleScope.launch {
                                        try {
                                            val response = runCatching {
                                                LocalCommandHandler.handle(this@MainActivity, question) ?: if (modelReady && localModel.isReady) {
                                                    localModel.generate(question).ifBlank {
                                                        "Offline AI ശൂന്യമായ മറുപടിയാണ് നൽകിയത്. ചോദ്യം കുറച്ച് മാറ്റി വീണ്ടും അയക്കൂ."
                                                    }
                                                } else if (online) {
                                                    "Offline AI ഇപ്പോൾ ലോഡ് ചെയ്തിട്ടില്ല. Model status വീണ്ടും പരിശോധിച്ച് ആപ്പ് തുറക്കുക."
                                                } else {
                                                    "Offline AI Model ലോഡ് ചെയ്തിട്ടില്ല. ഇന്റർനെറ്റ് കണക്റ്റ് ചെയ്ത് മോഡൽ ലോഡ് ചെയ്യുക."
                                                }
                                            }.getOrElse { error ->
                                                "AI മറുപടി തയ്യാറാക്കുമ്പോൾ പിശക് സംഭവിച്ചു: " + (error.message ?: error.javaClass.simpleName) +
                                                    ". ആപ്പ് അടച്ച് വീണ്ടും തുറന്ന് ശ്രമിക്കൂ."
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
                            ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF9BE7B0)) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("മലയാളം ശബ്ദ മറുപടി", color = Color(0xFFD4E5D8), style = MaterialTheme.typography.bodySmall)
                                Text(if (offlineMalayalamVoiceReady) "Offline Malayalam voice ലഭ്യമാണ്" else "ഫോണിൽ offline Malayalam voice install ചെയ്താൽ ലഭിക്കും", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(checked = voiceReplyEnabled, onCheckedChange = { voiceReplyEnabled = it })
                        }
                        Text("Mic input Android speech service ഉപയോഗിക്കുന്നു. Offline Malayalam recognition ഫോണിൽ ലഭ്യമായ language pack അനുസരിച്ചിരിക്കും.", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Chat history ഈ ഫോണിൽ സൂക്ഷിക്കുന്നു • Free-only പദ്ധതി", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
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
