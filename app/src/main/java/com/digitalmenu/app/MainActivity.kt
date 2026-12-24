package com.digitalmenu.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

data class Dish(val id: String, val name: String, val price: String, val category: String, val description: String = "", val available: Boolean = true)

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("digital_menu", MODE_PRIVATE) }
    private val dishes = mutableStateListOf<Dish>()
    private var restaurant by mutableStateOf("My Restaurant")
    private var menuUrl by mutableStateOf("")
    private var qrBitmap: Bitmap? = null
    private val saveQr = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
        if (uri != null) {
            notice = try {
                val bitmap = qrBitmap ?: error("No QR generated")
                contentResolver.openOutputStream(uri)?.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    ?: error("Unable to open file")
                "QR saved"
            } catch (e: Exception) { "QR save failed: ${e.message}" }
        }
    }
    private var exportText = ""
    private var notice by mutableStateOf("")
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri: Uri? ->
        if (uri != null) {
            notice = try {
                contentResolver.openOutputStream(uri)?.use { it.write(exportText.toByteArray(Charsets.UTF_8)) }
                    ?: error("Unable to open file")
                "Menu exported"
            } catch (e: Exception) { "Export failed: ${e.message}" }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restaurant = prefs.getString("restaurant", "My Restaurant") ?: "My Restaurant"
        menuUrl = prefs.getString("menu_url", "") ?: ""
        val arr = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrElse { JSONArray() }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            dishes.add(Dish(o.optString("id").ifBlank { UUID.randomUUID().toString() }, o.optString("name"), o.optString("price"), o.optString("category"), o.optString("description"), o.optBoolean("available", true)))
        }
        setContent {
            val green = Color(0xFF16834A)
            MaterialTheme(colorScheme = lightColorScheme(primary = green, background = Color(0xFFF5F7F5), surface = Color.White)) {
                var page by remember { mutableStateOf("home") }
                var editing by remember { mutableStateOf<String?>(null) }
                var name by remember { mutableStateOf("") }
                var price by remember { mutableStateOf("") }
                var category by remember { mutableStateOf("") }
                var description by remember { mutableStateOf("") }
                var available by remember { mutableStateOf(true) }
                var search by remember { mutableStateOf("") }
                var deleting by remember { mutableStateOf<Dish?>(null) }
                var restaurantInput by remember { mutableStateOf(restaurant) }
                fun edit(d: Dish?) {
                    editing = d?.id; name = d?.name ?: ""; price = d?.price ?: ""
                    category = d?.category ?: ""; description = d?.description ?: ""; available = d?.available ?: true
                    page = "edit"
                }
                BackHandler(enabled = page != "home") { page = if (page == "edit") "menu" else "home" }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                        Text("DIGITAL MENU", color = green, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Spacer(Modifier.height(16.dp))
                        when (page) {
                            "home" -> {
                                Heading(restaurant)
                                Text("Restaurant dashboard")
                                Spacer(Modifier.height(20.dp))
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp)) {
                                        Text("Menu items")
                                        Text("${dishes.size}", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                                        Text("${dishes.count { it.available }} available")
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                Action("Manage menu") { page = "menu" }
                                Action("Add dish") { edit(null) }
                                Action("Customer preview") { page = "preview" }
                                Action("Premium QR code") { page = "qr" }
                                Action("Restaurant settings") { restaurantInput = restaurant; page = "settings" }
                                Action("Export customer menu (HTML)") {
                                    exportText = menuHtml()
                                    export.launch("restaurant-menu.html")
                                }
                                if (notice.isNotBlank()) { Text(notice); TextButton(onClick = { notice = "" }) { Text("Dismiss") } }
                            }
                            "menu" -> {
                                Heading("Manage menu")
                                Action("Add dish") { edit(null) }
                                OutlinedTextField(search, { search = it }, label = { Text("Search dishes") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                val filtered = dishes.filter { it.name.contains(search, true) || it.category.contains(search, true) }
                                if (filtered.isEmpty()) Text("No matching dishes.")
                                filtered.forEach { d ->
                                    Spacer(Modifier.height(12.dp))
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text(d.name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                            Text("${d.category} • ₹${d.price}")
                                            if (d.description.isNotBlank()) Text(d.description)
                                            Row {
                                                Text(if (d.available) "Available" else "Sold out", Modifier.weight(1f))
                                                Switch(checked = d.available, onCheckedChange = { value ->
                                                    val i = dishes.indexOfFirst { it.id == d.id }
                                                    if (i >= 0) { dishes[i] = d.copy(available = value); save() }
                                                })
                                            }
                                            Row {
                                                TextButton(onClick = { edit(d) }) { Text("Edit") }
                                                TextButton(onClick = { deleting = d }) { Text("Delete") }
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { page = "home" }) { Text("Back") }
                            }
                            "edit" -> {
                                Heading(if (editing == null) "Add dish" else "Edit dish")
                                Field(name, { name = it }, "Dish name")
                                Field(price, { price = it }, "Price (₹)", true)
                                Field(category, { category = it }, "Category (e.g. Drinks)")
                                Field(description, { description = it }, "Description (optional)")
                                Row { Text("Available", Modifier.weight(1f)); Switch(available, { available = it }) }
                                val valid = name.isNotBlank() && category.isNotBlank() && (price.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true)
                                Button(onClick = {
                                    val d = Dish(editing ?: UUID.randomUUID().toString(), name.trim(), price.trim(), category.trim(), description.trim(), available)
                                    val i = dishes.indexOfFirst { it.id == editing }
                                    if (i >= 0) dishes[i] = d else dishes.add(d)
                                    save(); page = "menu"
                                }, enabled = valid, modifier = Modifier.fillMaxWidth()) { Text("Save dish") }
                                TextButton(onClick = { page = "menu" }) { Text("Cancel") }
                            }
                            "preview" -> {
                                Heading(restaurant)
                                Text("Customer menu preview")
                                val visible = dishes.filter { it.available }
                                if (visible.isEmpty()) Text("No available dishes.")
                                visible.groupBy { it.category }.forEach { (cat, list) ->
                                    Spacer(Modifier.height(16.dp)); Text(cat, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = green)
                                    list.forEach { d ->
                                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                            Column(Modifier.padding(14.dp)) {
                                                Text("${d.name}  •  ₹${d.price}", fontWeight = FontWeight.Bold)
                                                if (d.description.isNotBlank()) Text(d.description)
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { page = "home" }) { Text("Back") }
                            }
                            "qr" -> {
                                var urlInput by remember { mutableStateOf(menuUrl) }
                                var generated by remember { mutableStateOf<Bitmap?>(null) }
                                var qrError by remember { mutableStateOf("") }
                                Heading("Menu QR Studio")
                                Text("Create a scannable QR for your published menu.")
                                Spacer(Modifier.height(16.dp))
                                Field(urlInput, { urlInput = it; generated = null; qrError = "" }, "Public menu URL (https://)")
                                Action("Generate QR") {
                                    val url = urlInput.trim()
                                    val parsed = runCatching { java.net.URI(url) }.getOrNull()
                                    if (parsed == null || parsed.scheme != "https" || parsed.host.isNullOrBlank()) {
                                        qrError = "Enter a valid HTTPS menu URL."
                                    } else {
                                        try {
                                            val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1024, 1024)
                                            val pixels = IntArray(1024 * 1024) { i -> if (matrix[i % 1024, i / 1024]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
                                            generated = Bitmap.createBitmap(pixels, 1024, 1024, Bitmap.Config.ARGB_8888)
                                            menuUrl = url
                                            prefs.edit().putString("menu_url", url).apply()
                                            qrError = ""
                                        } catch (e: Exception) { qrError = "Could not generate QR: ${e.message}" }
                                    }
                                }
                                if (qrError.isNotBlank()) Text(qrError, color = MaterialTheme.colorScheme.error)
                                generated?.let { bitmap ->
                                    Spacer(Modifier.height(20.dp))
                                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF102D20))) {
                                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                            Text(restaurant, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                                            Text("SCAN TO VIEW MENU", color = Color(0xFFB8E5C8), letterSpacing = 2.sp, fontSize = 12.sp)
                                            Spacer(Modifier.height(18.dp))
                                            Image(bitmap.asImageBitmap(), contentDescription = "Menu QR code", modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White, RoundedCornerShape(12.dp)).padding(12.dp))
                                        }
                                    }
                                    Action("Save QR as PNG") { qrBitmap = bitmap; saveQr.launch("menu-qr.png") }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Publish the menu online first. This QR opens the URL; it does not publish local dishes.")
                                TextButton(onClick = { page = "home" }) { Text("Back") }
                            }
                            "settings" -> {
                                Heading("Restaurant settings")
                                Field(restaurantInput, { restaurantInput = it }, "Restaurant name")
                                Button(onClick = {
                                    restaurant = restaurantInput.trim()
                                    prefs.edit().putString("restaurant", restaurant).apply()
                                    page = "home"
                                }, enabled = restaurantInput.isNotBlank()) { Text("Save") }
                                TextButton(onClick = { page = "home" }) { Text("Cancel") }
                            }
                        }
                    }
                }
                deleting?.let { d ->
                    AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete dish?") },
                        text = { Text("Remove ${d.name} from the menu?") },
                        confirmButton = { TextButton(onClick = { dishes.removeAll { it.id == d.id }; save(); deleting = null }) { Text("Delete") } },
                        dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
                }
            }
        }
    }
    private fun save() {
        val arr = JSONArray()
        dishes.forEach { d -> arr.put(JSONObject().put("id", d.id).put("name", d.name).put("price", d.price).put("category", d.category).put("description", d.description).put("available", d.available)) }
        prefs.edit().putString("items", arr.toString()).apply()
    }
    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun menuHtml(): String = buildString {
        append("<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>Menu</title><style>body{font:16px system-ui;max-width:650px;margin:auto;padding:24px;color:#18251c}h1,h2{color:#16834a}article{padding:14px;border-bottom:1px solid #ddd}p{margin:5px 0}</style></head><body>")
        append("<h1>${escape(restaurant)}</h1>")
        dishes.filter { it.available }.groupBy { it.category }.forEach { (cat, list) ->
            append("<h2>${escape(cat)}</h2>")
            list.forEach { d -> append("<article><strong>${escape(d.name)} — ₹${escape(d.price)}</strong><p>${escape(d.description)}</p></article>") }
        }
        append("</body></html>")
    }
}

@Composable private fun Heading(s: String) {
    Text(s, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
}
@Composable private fun Action(s: String, click: () -> Unit) {
    Button(onClick = click, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Text(s) }
}
@Composable private fun Field(value: String, change: (String) -> Unit, label: String, numeric: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) }, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}
