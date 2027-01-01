package com.azai.commander.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiConfig
import com.azai.commander.data.AzaiMemorySeeder
import com.azai.commander.data.MemoryEntity
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.EmeraldOk
import com.azai.commander.ui.theme.GlassBorder
import com.azai.commander.ui.theme.NeonCrimson
import com.azai.commander.ui.theme.ObsidianBg
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SolarGold
import com.azai.commander.ui.theme.SurfaceCard
import com.azai.commander.ui.theme.TextMuted
import com.azai.commander.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class VisualMemoryItem(
    val id: String,
    val label: String,
    val path: String,
    val date: String
)

private fun parseVisualMemories(raw: String): List<VisualMemoryItem> {
    val out = mutableListOf<VisualMemoryItem>()
    try {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                VisualMemoryItem(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    path = o.optString("path"),
                    date = o.optString("date")
                )
            )
        }
    } catch (_: Exception) {}
    return out
}

private fun encodeVisualMemories(items: List<VisualMemoryItem>): String {
    val arr = JSONArray()
    items.forEach {
        arr.put(JSONObject().put("id", it.id).put("label", it.label).put("path", it.path).put("date", it.date))
    }
    return arr.toString()
}

@Composable
fun MemoryVaultScreen() {
    val context = LocalContext.current
    val dao = AzaiApp.instance.database.dao()
    val memories by dao.observeMemories().collectAsState(initial = emptyList())
    val logs by dao.observeActionLogs().collectAsState(initial = emptyList())
    val config by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig())
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Facts, 1 = Visual Memory, 2 = Action Logs
    var newMemory by remember { mutableStateOf("") }
    var visualLabel by remember { mutableStateOf("") }
    val visualItems = remember(config.visualMemoriesJson) { parseVisualMemories(config.visualMemoriesJson) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val dir = File(context.filesDir, "visual_memory").apply { mkdirs() }
                    val id = System.currentTimeMillis().toString()
                    val dest = File(dir, "vm_$id.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                    val cleanLabel = visualLabel.trim().ifBlank { "Visual Memory #${visualItems.size + 1}" }
                    val updated = visualItems + VisualMemoryItem(id = id, label = cleanLabel, path = dest.absolutePath, date = dateStr)
                    AzaiApp.instance.preferences.update { it.copy(visualMemoriesJson = encodeVisualMemories(updated)) }
                    visualLabel = ""
                } catch (_: Exception) {}
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0F1F), ObsidianBg)))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("𝐀ᴢᴀɪ 𝐌ᴇᴍᴏʀʏ 𝐕ᴀᴜʟᴛ", fontSize = 21.sp, fontWeight = FontWeight.Black, color = TextPrimary)
            TextButton(onClick = {
                scope.launch(Dispatchers.IO) { AzaiMemorySeeder.seedMissing(dao) }
            }) {
                Icon(Icons.Default.Sync, contentDescription = "Sync Projects", tint = ElectricCyan)
                Text(" 𝐒ʏɴᴄ", color = ElectricCyan, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                0 to "𝐅ᴀᴄᴛs (${memories.size})",
                1 to "𝐕ɪsᴜᴀʟ (${visualItems.size})",
                2 to "𝐋ᴏɢs (${logs.size})"
            ).forEach { (idx, title) ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(title, fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newMemory,
                        onValueChange = { newMemory = it },
                        placeholder = { Text("Nayi permanent memory add kar...", color = TextMuted, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    IconButton(onClick = {
                        if (newMemory.isNotBlank()) {
                            val txt = newMemory.trim()
                            newMemory = ""
                            scope.launch(Dispatchers.IO) {
                                dao.insertMemory(MemoryEntity(category = "Personal", content = txt))
                            }
                        }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Add", tint = ElectricCyan)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(memories, key = { it.id }) { mem ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                            modifier = Modifier.fillMaxWidth().border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(mem.category.uppercase(), color = ElectricCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    Text(mem.content, color = TextPrimary, fontSize = 13.sp)
                                }
                                IconButton(onClick = {
                                    scope.launch(Dispatchers.IO) { dao.deleteMemory(mem.id) }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NeonCrimson)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = visualLabel,
                        onValueChange = { visualLabel = it },
                        placeholder = { Text("Label (e.g. My Face, Desk, Notes)...", color = TextMuted, fontSize = 12.5.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Button(
                        onClick = { photoPicker.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add Photo", tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (visualItems.isEmpty()) {
                    Text(
                        "Koi Visual Memory saved nahi hai. Label daal kar photo select kar — AZAI use date ke saath yaad rakhega.",
                        color = TextMuted,
                        fontSize = 12.5.sp
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(visualItems.reversed(), key = { it.id }) { item ->
                            val bmp = remember(item.path) {
                                try {
                                    if (File(item.path).exists()) BitmapFactory.decodeFile(item.path) else null
                                } catch (_: Exception) { null }
                            }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                                modifier = Modifier.fillMaxWidth().border(1.dp, SapphireAura.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = item.label,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(CharcoalBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("IMG", color = TextMuted, fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("Saved • ${item.date}", color = ElectricCyan, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            try { File(item.path).delete() } catch (_: Exception) {}
                                            val remaining = visualItems.filterNot { it.id == item.id }
                                            AzaiApp.instance.preferences.update {
                                                it.copy(visualMemoriesJson = encodeVisualMemories(remaining))
                                            }
                                        }
                                    }) {
                                        Text("FORGET", color = NeonCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(logs, key = { it.id }) { log ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                            modifier = Modifier.fillMaxWidth().border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.actionName, color = SolarGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(log.status, color = if (log.status == "SUCCESS") EmeraldOk else NeonCrimson, fontSize = 11.sp)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(log.details, color = TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
