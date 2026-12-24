package com.digitalmenu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("digital_menu", MODE_PRIVATE)
        val items = mutableStateListOf<MenuItem>()
        val saved = runCatching { JSONArray(prefs.getString("items", "[]")) }.getOrElse { JSONArray() }
        for (i in 0 until saved.length()) {
            val obj = saved.optJSONObject(i) ?: continue
            items.add(MenuItem(obj.optString("name"), obj.optString("price"), obj.optString("category")))
        }
        fun save() {
            val arr = JSONArray()
            items.forEach { arr.put(JSONObject().put("name", it.name).put("price", it.price).put("category", it.category)) }
            prefs.edit().putString("items", arr.toString()).apply()
        }
        setContent {
            val dark = Color(0xFF101820)
            val green = Color(0xFF16834A)
            var page by remember { mutableStateOf("home") }
            var name by remember { mutableStateOf("") }
            var price by remember { mutableStateOf("") }
            var category by remember { mutableStateOf("Main course") }
            var editing by remember { mutableStateOf(-1) }
            BackHandler(enabled = page != "home") { page = "home" }
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF70DB9A), background = dark, surface = Color(0xFF1D2933))) {
                Surface(modifier = Modifier.fillMaxSize(), color = dark) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                        Spacer(Modifier.height(24.dp))
                        Text("DIGITAL MENU", color = Color(0xFF70DB9A), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Spacer(Modifier.height(12.dp))
                        when (page) {
                            "home" -> {
                                Text("Restaurant dashboard", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                Text("Manage your restaurant menu.", color = Color.LightGray)
                                Spacer(Modifier.height(28.dp))
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2933)), shape = RoundedCornerShape(20.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                                        Text("Menu items", color = Color.LightGray)
                                        Text("${items.size}", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(24.dp))
                                Button(onClick = { name = ""; price = ""; category = "Main course"; editing = -1; page = "edit" }, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = green)) { Text("Add menu item") }
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = { page = "list" }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("View menu") }
                            }
                            "list" -> {
                                Text("Your menu", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                if (items.isEmpty()) Text("No items yet.", color = Color.LightGray)
                                items.forEachIndexed { index, item ->
                                    Spacer(Modifier.height(12.dp))
                                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2933))) {
                                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                            Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                            Text("₹${item.price} • ${item.category}", color = Color.LightGray)
                                            Row {
                                                TextButton(onClick = { editing = index; name = item.name; price = item.price; category = item.category; page = "edit" }) { Text("Edit") }
                                                TextButton(onClick = { items.removeAt(index); save() }) { Text("Delete") }
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { page = "home" }) { Text("Back") }
                            }
                            "edit" -> {
                                Text(if (editing < 0) "Add item" else "Edit item", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(20.dp))
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food name") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (₹)") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(20.dp))
                                Button(onClick = {
                                    val item = MenuItem(name.trim(), price.trim(), category.trim())
                                    if (editing in items.indices) items[editing] = item else items.add(item)
                                    save()
                                    page = "list"
                                }, enabled = name.isNotBlank() && (price.toDoubleOrNull() ?: -1.0) >= 0 && category.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = green)) { Text("Save item") }
                                TextButton(onClick = { page = "home" }) { Text("Cancel") }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class MenuItem(val name: String, val price: String, val category: String)
