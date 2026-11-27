package com.dustomuet.gta6tracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.ByteArrayOutputStream

enum class MissionType(val label: String, val color: Color) {
    MAIN("Principale", Color(0xFF22D3EE)),
    OPTIONAL("Facultative", Color(0xFFFBBF24)),
    SECRET("Secrète", Color(0xFFC084FC))
}

data class MissionItem(
    val id: String,
    val title: String,
    val type: MissionType,
    val chapter: String,
    val done: Boolean = false,
    val proofBase64: String? = null,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f
)

data class CheatItem(
    val id: String,
    val effect: String,
    val code: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFFF4D8D),
                    secondary = Color(0xFF22D3EE),
                    background = Color(0xFF0C0F17),
                    surface = Color(0xFF141926)
                )
            ) {
                Gta6AndroidApp()
            }
        }
    }
}

fun bitmapToBase64(bitmap: Bitmap): String {
    val targetWidth = 800
    val targetHeight = (bitmap.height * (targetWidth.toFloat() / bitmap.width.coerceAtLeast(1)))
        .toInt()
        .coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    val stream = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 70, stream)
    return Base64.encodeToString(stream.toByteArray(), Base64.DEFAULT)
}

fun base64ToBitmap(base64: String): Bitmap? {
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun Gta6AndroidApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("gta6_android_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    val defaultMissions = remember {
        listOf(
            MissionItem("m1", "Prologue — Premier coup", MissionType.MAIN, "Chapitre 1", xRatio = 0.28f, yRatio = 0.80f),
            MissionItem("m2", "Gone Fishing", MissionType.MAIN, "Chapitre 1", xRatio = 0.36f, yRatio = 0.82f),
            MissionItem("m3", "Coming Home", MissionType.MAIN, "Chapitre 2", xRatio = 0.22f, yRatio = 0.52f),
            MissionItem("m4", "Welcome to Vice City", MissionType.MAIN, "Chapitre 3", xRatio = 0.75f, yRatio = 0.55f),
            MissionItem("m5", "Grand Final de Léonida", MissionType.MAIN, "Chapitre 5", xRatio = 0.72f, yRatio = 0.34f),
            MissionItem("o1", "Course clandestine sur Ocean Drive", MissionType.OPTIONAL, "Chapitre 3", xRatio = 0.78f, yRatio = 0.58f),
            MissionItem("o2", "Chasse aux primes de Port Gellhorn", MissionType.OPTIONAL, "Chapitre 2", xRatio = 0.20f, yRatio = 0.47f),
            MissionItem("s1", "Mission secrète : Signal des Grassrivers", MissionType.SECRET, "Exploration", xRatio = 0.48f, yRatio = 0.56f),
            MissionItem("s2", "Mission secrète : Bunker du Mont Kalaga", MissionType.SECRET, "Exploration", xRatio = 0.36f, yRatio = 0.20f)
        )
    }

    val defaultCheats = remember {
        listOf(
            CheatItem("c1", "Indice de recherche +1 étoile", "R1, R1, Cercle, R2, Gauche, Droite, Gauche, Droite"),
            CheatItem("c2", "Indice de recherche -1 étoile", "R1, R1, Cercle, R2, Droite, Gauche, Droite, Gauche"),
            CheatItem("c3", "Météo tropicale / Orage", "R2, Croix, L1, L1, L2, L2, L2, Carré"),
            CheatItem("c4", "Faire apparaître un hors-bord rapide", "Triangle, Triangle, Carré, Cercle, Croix, L1, L1, Bas")
        )
    }

    var missions by remember {
        val saved = prefs.getString("missions_json", null)
        val type = object : TypeToken<List<MissionItem>>() {}.type
        mutableStateOf<List<MissionItem>>(
            if (saved != null) gson.fromJson(saved, type) else defaultMissions
        )
    }

    var cheats by remember {
        val saved = prefs.getString("cheats_json", null)
        val type = object : TypeToken<List<CheatItem>>() {}.type
        mutableStateOf<List<CheatItem>>(
            if (saved != null) gson.fromJson(saved, type) else defaultCheats
        )
    }

    var customMapBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeProofMissionId by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedTab by remember { mutableStateOf(0) }
    var newMissionTitle by remember { mutableStateOf("") }
    var newMissionType by remember { mutableStateOf(MissionType.MAIN) }
    var newCheatEffect by remember { mutableStateOf("") }
    var newCheatCode by remember { mutableStateOf("") }

    fun persist() {
        prefs.edit()
            .putString("missions_json", gson.toJson(missions))
            .putString("cheats_json", gson.toJson(cheats))
            .apply()
    }

    val mapPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { input ->
                customMapBitmap = BitmapFactory.decodeStream(input)
            }
        }
    }

    val proofPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val targetId = activeProofMissionId
        if (uri != null && targetId != null) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                if (bmp != null) {
                    val b64 = bitmapToBase64(bmp)
                    missions = missions.map { m ->
                        if (m.id == targetId) m.copy(done = true, proofBase64 = b64) else m
                    }
                    persist()
                }
            }
        }
        activeProofMissionId = null
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        val targetId = activeProofMissionId
        if (bmp != null && targetId != null) {
            val b64 = bitmapToBase64(bmp)
            missions = missions.map { m ->
                if (m.id == targetId) m.copy(done = true, proofBase64 = b64) else m
            }
            persist()
        }
        activeProofMissionId = null
    }

    val mainMissions = missions.filter { it.type == MissionType.MAIN }
    val mainDoneCount = mainMissions.count { it.done }
    val isGameFinished = mainMissions.isNotEmpty() && mainDoneCount == mainMissions.size

    var zoom by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0F17))
            .padding(10.dp)
    ) {
        Text(
            text = "GTA VI // LÉONIDA ANDROID",
            color = Color(0xFFFF4D8D),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp
        )
        Text(
            text = "Histoire : $mainDoneCount/${mainMissions.size} • Total : ${missions.count { it.done }}/${missions.size}",
            color = Color(0xFF98A2B8),
            fontSize = 13.sp
        )

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF08131D))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.8f, 3.5f)
                        offset += pan
                    }
                }
        ) {
            if (customMapBitmap != null) {
                Image(
                    bitmap = customMapBitmap!!.asImageBitmap(),
                    contentDescription = "Carte Léonida",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = Path().apply {
                        moveTo(size.width * 0.25f, size.height * 0.12f)
                        lineTo(size.width * 0.78f, size.height * 0.18f)
                        lineTo(size.width * 0.84f, size.height * 0.65f)
                        lineTo(size.width * 0.65f, size.height * 0.75f)
                        lineTo(size.width * 0.18f, size.height * 0.64f)
                        close()
                    }
                    drawPath(path, color = Color(0xFF172A28))
                    drawPath(path, color = Color(0xFF2DD4BF), style = Stroke(width = 4f))
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val w = maxWidth
                val h = maxHeight
                missions.forEach { m ->
                    val badgeColor = if (m.done) Color(0xFF22C55E) else m.type.color
                    Surface(
                        onClick = {
                            missions = missions.map { if (it.id == m.id) it.copy(done = !it.done) else it }
                            persist()
                        },
                        color = Color(0xEE141926),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.offset(
                            x = (w * m.xRatio * zoom + offset.x.dp - 20.dp).coerceIn(0.dp, (w - 70.dp).coerceAtLeast(0.dp)),
                            y = (h * m.yRatio * zoom + offset.y.dp - 12.dp).coerceIn(0.dp, (h - 28.dp).coerceAtLeast(0.dp))
                        )
                    ) {
                        Text(
                            text = (if (m.done) "✓ " else "") + m.title.take(16),
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { mapPickerLauncher.launch("image/*") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("🗺️ Map", fontSize = 11.sp)
                }
                Button(
                    onClick = {
                        zoom = 1f
                        offset = Offset.Zero
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Reset", fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                Text("Missions & Preuves", modifier = Modifier.padding(10.dp), fontSize = 13.sp)
            }
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                Text(
                    text = if (isGameFinished) "🔓 Codes Triche" else "🔒 Codes Triche",
                    modifier = Modifier.padding(10.dp),
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (selectedTab == 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newMissionTitle,
                    onValueChange = { newMissionTitle = it },
                    placeholder = { Text("Nouvelle mission...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    newMissionType = when (newMissionType) {
                        MissionType.MAIN -> MissionType.OPTIONAL
                        MissionType.OPTIONAL -> MissionType.SECRET
                        MissionType.SECRET -> MissionType.MAIN
                    }
                }) {
                    Text(newMissionType.label, fontSize = 11.sp)
                }
                Button(onClick = {
                    if (newMissionTitle.isNotBlank()) {
                        missions = listOf(
                            MissionItem(
                                id = "m_${System.currentTimeMillis()}",
                                title = newMissionTitle.trim(),
                                type = newMissionType,
                                chapter = "Perso",
                                xRatio = (0.25f..0.75f).random(),
                                yRatio = (0.25f..0.75f).random()
                            )
                        ) + missions
                        newMissionTitle = ""
                        persist()
                    }
                }) {
                    Text("+", fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(missions, key = { it.id }) { m ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2334))) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = m.done,
                                    onCheckedChange = { checked ->
                                        missions = missions.map { if (it.id == m.id) it.copy(done = checked) else it }
                                        persist()
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.title,
                                        color = if (m.done) Color(0xFF98A2B8) else Color.White,
                                        textDecoration = if (m.done) TextDecoration.LineThrough else TextDecoration.None,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "${m.type.label} • ${m.chapter}",
                                        color = m.type.color,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        activeProofMissionId = m.id
                                        cameraLauncher.launch(null)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("📷 Photo écran", fontSize = 11.sp)
                                }
                                Button(
                                    onClick = {
                                        activeProofMissionId = m.id
                                        proofPickerLauncher.launch("image/*")
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("🖼️ Capture", fontSize = 11.sp)
                                }
                                m.proofBase64?.let { b64 ->
                                    val bmp = remember(b64) { base64ToBitmap(b64) }
                                    bmp?.let {
                                        Button(
                                            onClick = { previewBitmap = it },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Voir preuve", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (!isGameFinished) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1624))) {
                    Text(
                        text = "🔒 Termine toutes les missions Principales ($mainDoneCount/${mainMissions.size}) pour débloquer les codes de triche de fin de jeu.",
                        color = Color(0xFFFF8AB3),
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newCheatEffect,
                        onValueChange = { newCheatEffect = it },
                        placeholder = { Text("Effet du code", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newCheatCode,
                        onValueChange = { newCheatCode = it },
                        placeholder = { Text("Combinaison", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newCheatEffect.isNotBlank() && newCheatCode.isNotBlank()) {
                            cheats = listOf(
                                CheatItem("c_${System.currentTimeMillis()}", newCheatEffect.trim(), newCheatCode.trim())
                            ) + cheats
                            newCheatEffect = ""
                            newCheatCode = ""
                            persist()
                        }
                    }) {
                        Text("+", fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(cheats, key = { it.id }) { c ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2334))) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(c.effect, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(c.code, color = Color(0xFF22D3EE), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    previewBitmap?.let { bmp ->
        AlertDialog(
            onDismissRequest = { previewBitmap = null },
            confirmButton = {
                Button(onClick = { previewBitmap = null }) { Text("Fermer") }
            },
            text = {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Preuve",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}

private fun ClosedFloatingPointRange<Float>.random(): Float =
    start + Math.random().toFloat() * (endInclusive - start)
