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
                                var generated by remember { mutableStateOf<Bitmap?>(null) }
                                var qrError by remember { mutableStateOf("") }
                                Heading("Customer QR Export")
                                Text("Create a printable QR card from your current menu.")
                                Text("This QR contains a snapshot. Export a new QR after changing the menu.")
                                Action("Generate customer QR") {
                                    if (dishes.none { it.available }) {
                                        qrError = "Add at least one available dish first."
                                    } else {
                                        try {
                                            generated = customerQr()
                                            qrError = ""
                                        } catch (e: Exception) {
                                            generated = null
                                            qrError = "Menu too large for a QR. Reduce descriptions or number of dishes."
                                        }
                                    }
                                }
                                if (qrError.isNotBlank()) Text(qrError, color = MaterialTheme.colorScheme.error)
                                generated?.let { bitmap ->
                                    Image(bitmap.asImageBitmap(), contentDescription = "Customer QR card", modifier = Modifier.fillMaxWidth().aspectRatio(0.82f))
                                    Action("Export customer QR PNG") { qrBitmap = bitmap; saveQr.launch("customer-menu-qr.png") }
                                }
                                Text("Enable GitHub Pages for the customer menu viewer before scanning.")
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
    private fun customerQr(): Bitmap {
        val items = JSONArray()
        dishes.filter { it.available }.forEach { d ->
            items.put(JSONObject().put("name", d.name).put("price", d.price).put("category", d.category).put("description", d.description))
        }
        val json = JSONObject().put("name", restaurant).put("items", items).toString()
        val bytes = java.io.ByteArrayOutputStream()
        java.util.zip.DeflaterOutputStream(bytes).use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val payload = android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        val url = "https://rajusreeragh9-rgb.github.io/MIVQO-AI/#" + payload
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1024, 1024)
        val pixels = IntArray(1024 * 1024) { i -> if (matrix[i % 1024, i / 1024]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
        val qr = Bitmap.createBitmap(pixels, 1024, 1024, Bitmap.Config.ARGB_8888)
        val card = Bitmap.createBitmap(1200, 1460, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(card)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(android.graphics.Color.rgb(16, 45, 32))
        paint.color = android.graphics.Color.WHITE
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.textSize = 52f
        val title = android.text.TextUtils.ellipsize(restaurant, android.text.TextPaint(paint), 1060f, android.text.TextUtils.TruncateAt.END).toString()
        canvas.drawText(title, 600f, 78f, paint)
        paint.textSize = 27f
        paint.color = android.graphics.Color.rgb(184, 229, 200)
        canvas.drawText("SCAN TO VIEW MENU", 600f, 125f, paint)
        canvas.drawBitmap(qr, null, android.graphics.Rect(88, 170, 1112, 1194), null)
        paint.textSize = 34f
        canvas.drawText("Open camera and scan", 600f, 1270f, paint)
        return card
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
