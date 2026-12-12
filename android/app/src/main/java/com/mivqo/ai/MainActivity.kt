package com.mivqo.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private data class ChatMessage(val fromUser: Boolean, val text: String)

class MainActivity : ComponentActivity() {
    private val localModel: LocalModelRuntime = UnavailableLocalModelRuntime()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("mivqo_chat", Context.MODE_PRIVATE)
        val initial = prefs.getString("messages", null)
        setContent {
            var online by remember { mutableStateOf(hasInternet()) }
            var draft by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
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
                                Text(if (online) "ONLINE • Cloud AI setup pending" else "OFFLINE • Local model not installed", style = MaterialTheme.typography.labelSmall, color = if (online) Color(0xFF8BD6A2) else Color(0xFFFFC078))
                            }
                            Text("8 GB", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(12.dp))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF18251D))) {
                            Text(
                                if (online) "Internet ലഭ്യമാണ്. Cloud AI ബന്ധിപ്പിക്കുന്ന ഘട്ടം ബാക്കിയുണ്ട്." else "ഇന്റർനെറ്റ് ഇല്ല. Offline AI Model ഇൻസ്റ്റാൾ ചെയ്തിട്ടില്ലാത്തതിനാൽ ഇപ്പോൾ മറുപടി സൃഷ്ടിക്കാനാവില്ല.",
                                modifier = Modifier.padding(12.dp),
                                color = Color(0xFFD4E5D8),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(12.dp))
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
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                enabled = draft.isNotBlank() && !busy,
                                onClick = {
                                    val question = draft.trim()
                                    draft = ""
                                    messages.add(ChatMessage(true, question))
                                    persist(messages, prefs)
                                    busy = true
                                    lifecycleScope.launch {
                                        val response = if (online) {
                                            "Online AI സേവനം ഇനിയും കണക്ട് ചെയ്തിട്ടില്ല. ഇപ്പോൾ യഥാർത്ഥ മറുപടി നൽകാൻ കഴിയില്ല."
                                        } else {
                                            "Offline AI Model ഇപ്പോഴും ഇൻസ്റ്റാൾ ചെയ്തിട്ടില്ല. Model ചേർത്ത ശേഷം ഇന്റർനെറ്റ് ഇല്ലാതെയും മറുപടി നൽകാം."
                                        }
                                        messages.add(ChatMessage(false, response))
                                        persist(messages, prefs)
                                        busy = false
                                    }
                                }
                            ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF9BE7B0)) }
                        }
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
