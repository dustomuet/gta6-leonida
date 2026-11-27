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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.ByteArrayOutputStream

enum class MissionType(val label: String, val color: Color) {
    MAIN("Principale", Color(0xFFFF3B5C)),
    OPTIONAL("Facultative", Color(0xFFFBBF24)),
    SECRET("Secrète", Color(0xFFC084FC))
}

data class MissionItem(
    val id: String,
    val title: String,
    val type: MissionType,
    val region: String,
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
                    primary = Color(0xFFFF2E4C),
                    secondary = Color(0xFFFF6B81),
                    background = Color(0xFF070709),
                    surface = Color(0xFF141115)
                )
            ) {
                DustLeonidaApp()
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
fun DustLeonidaApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dusto_leonida_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    val defaultMissions = remember {
        listOf(
            MissionItem("m1", "Prologue — Premier coup", MissionType.MAIN, "Port Gellhorn", xRatio = 0.22f, yRatio = 0.55f),
            MissionItem("m2", "Gone Fishing", MissionType.MAIN, "Leonida Keys", xRatio = 0.52f, yRatio = 0.84f),
            MissionItem("m3", "Coming Home", MissionType.MAIN, "Grassrivers", xRatio = 0.34f, yRatio = 0.58f),
            MissionItem("m4", "Welcome to Vice City", MissionType.MAIN, "Vice City", xRatio = 0.78f, yRatio = 0.52f),
            MissionItem("m5", "Grand Final de Léonida", MissionType.MAIN, "Mount Kalaga", xRatio = 0.62f, yRatio = 0.20f),
            MissionItem("o1", "Course clandestine — Ocean Beach", MissionType.OPTIONAL, "Vice Beach", xRatio = 0.84f, yRatio = 0.44f),
            MissionItem("o2", "Chasse aux primes — Ambrosia", MissionType.OPTIONAL, "Ambrosia", xRatio = 0.50f, yRatio = 0.44f),
            MissionItem("o3", "Contrebande — VCIA", MissionType.OPTIONAL, "Vice City", xRatio = 0.72f, yRatio = 0.63f),
            MissionItem("s1", "Signal des marais — Grassrivers", MissionType.SECRET, "Grassrivers", xRatio = 0.29f, yRatio = 0.67f),
            MissionItem("s2", "Bunker du sommet — Mount Kalaga", MissionType.SECRET, "Mount Kalaga", xRatio = 0.46f, yRatio = 0.16f),
            MissionItem("s3", "Épave tropicale — Leonida Keys", MissionType.SECRET, "Leonida Keys", xRatio = 0.66f, yRatio = 0.87f)
        )
    }

    val defaultCheats = remember {
        listOf(
            CheatItem("c1", "Indice de recherche +1 étoile", "R1, R1, Cercle, R2, Gauche, Droite, Gauche, Droite"),
            CheatItem("c2", "Indice de recherche -1 étoile", "R1, R1, Cercle, R2, Droite, Gauche, Droite, Gauche"),
            CheatItem("c3", "Météo tempête Léonida", "R2, Croix, L1, L1, L2, L2, L2, Carré"),
            CheatItem("c4", "Faire apparaître un hors-bord", "Triangle, Triangle, Carré, Cercle, Croix, L1, L1, Bas")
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
    var selectedFilter by remember { mutableStateOf<MissionType?>(null) }
    var newMissionTitle by remember { mutableStateOf("") }
    var newMissionRegion by remember { mutableStateOf("Vice City") }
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
    val totalDoneCount = missions.count { it.done }
    val isGameFinished = mainMissions.isNotEmpty() && mainDoneCount == mainMissions.size
    val completionPercent = if (missions.isNotEmpty()) (totalDoneCount * 100) / missions.size else 0

    var zoom by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val glassCardShape = RoundedCornerShape(22.dp)
    val glassBg = Brush.verticalGradient(
        colors = listOf(Color(0xCC241216), Color(0xD9100C0E))
    )
    val glassBorder = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0x66FF4D6D), Color(0x22FFFFFF))))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF3A0912), Color(0xFF070709), Color(0xFF050506)),
                    center = Offset(400f, 180f),
                    radius = 950f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // En-tête style DUSTØ Hub
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Color(0x26FF2E4C),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x66FF2E4C)),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("🗺️", fontSize = 22.sp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "DUSTØ",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Léonida Map & Tracker",
                            color = Color(0xFFB3A8AC),
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    onClick = { mapPickerLauncher.launch("image/*") },
                    color = Color(0x26FF2E4C),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0x55FF4D6D)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("🖼️", fontSize = 18.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                // Carte principale Léonida dans un panneau vitré
                Card(
                    shape = glassCardShape,
                    border = glassBorder,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(255.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(glassBg)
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
                                val leonidaShape = Path().apply {
                                    moveTo(size.width * 0.34f, size.height * 0.08f)
                                    lineTo(size.width * 0.72f, size.height * 0.14f)
                                    lineTo(size.width * 0.88f, size.height * 0.56f)
                                    lineTo(size.width * 0.76f, size.height * 0.78f)
                                    lineTo(size.width * 0.44f, size.height * 0.92f)
                                    lineTo(size.width * 0.25f, size.height * 0.72f)
                                    lineTo(size.width * 0.14f, size.height * 0.52f)
                                    lineTo(size.width * 0.24f, size.height * 0.26f)
                                    close()
                                }
                                drawPath(leonidaShape, color = Color(0xFF1A1419))
                                drawPath(leonidaShape, color = Color(0xFFFF2E4C), style = Stroke(width = 3.5f))
                            }
                        }

                        // Labels des régions principales de Léonida
                        val regions = listOf(
                            Triple("Mount Kalaga", 0.48f, 0.14f),
                            Triple("Ambrosia", 0.50f, 0.38f),
                            Triple("Port Gellhorn", 0.20f, 0.48f),
                            Triple("Vice City", 0.79f, 0.48f),
                            Triple("Grassrivers", 0.36f, 0.66f),
                            Triple("Leonida Keys", 0.56f, 0.88f)
                        )

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val w = maxWidth
                            val h = maxHeight

                            regions.forEach { (name, rx, ry) ->
                                Text(
                                    text = name.uppercase(),
                                    color = Color(0x99FFFFFF),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.offset(
                                        x = (w * rx * zoom + offset.x.dp - 24.dp).coerceIn(0.dp, (w - 75.dp).coerceAtLeast(0.dp)),
                                        y = (h * ry * zoom + offset.y.dp - 8.dp).coerceIn(0.dp, (h - 20.dp).coerceAtLeast(0.dp))
                                    )
                                )
                            }

                            val visibleMissions = missions.filter { selectedFilter == null || it.type == selectedFilter }
                            visibleMissions.forEach { m ->
                                val badgeColor = if (m.done) Color(0xFF22C55E) else m.type.color
                                Surface(
                                    onClick = {
                                        missions = missions.map { if (it.id == m.id) it.copy(done = !it.done) else it }
                                        persist()
                                    },
                                    color = Color(0xE6140D10),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                                    modifier = Modifier.offset(
                                        x = (w * m.xRatio * zoom + offset.x.dp - 18.dp).coerceIn(0.dp, (w - 72.dp).coerceAtLeast(0.dp)),
                                        y = (h * m.yRatio * zoom + offset.y.dp - 10.dp).coerceIn(0.dp, (h - 26.dp).coerceAtLeast(0.dp))
                                    )
                                ) {
                                    Text(
                                        text = (if (m.done) "✓ " else "● ") + m.title.take(15),
                                        color = badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // Barre supérieure dans la carte : statut + boutons Map / Reset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xB30E0A0C))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "LÉONIDA • $completionPercent%",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = { mapPickerLauncher.launch("image/*") },
                                    color = Color(0xCC2A1016),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0x66FF4D6D))
                                ) {
                                    Text(
                                        text = "Map HD",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        zoom = 1f
                                        offset = Offset.Zero
                                    },
                                    color = Color(0xCC1C1417),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                                ) {
                                    Text(
                                        text = "Reset",
                                        color = Color(0xFFD5CDD0),
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Deux tuiles rapides inspirées de l'écran d'accueil
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = glassCardShape,
                        border = glassBorder,
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(glassBg)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🎯", fontSize = 18.sp)
                            Text(
                                text = "Histoire : $mainDoneCount/${mainMissions.size}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Card(
                        shape = glassCardShape,
                        border = glassBorder,
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(glassBg)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (isGameFinished) "🔓" else "🔒", fontSize = 18.sp)
                            Text(
                                text = if (isGameFinished) "Cheats : Débloqués" else "Cheats : Verrouillés",
                                color = if (isGameFinished) Color(0xFF4ADE80) else Color(0xFFFF6B81),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Filtres rapides
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("Tous", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFF2E4C),
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF181114),
                            labelColor = Color(0xFFD5CDD0)
                        )
                    )
                    MissionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedFilter == type,
                            onClick = { selectedFilter = if (selectedFilter == type) null else type },
                            label = { Text(type.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = type.color.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF181114),
                                labelColor = type.color
                            )
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Ajout de mission
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newMissionTitle,
                        onValueChange = { newMissionTitle = it },
                        placeholder = { Text("Ajouter mission...", fontSize = 12.sp, color = Color(0xFF8C8185)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF2E4C),
                            unfocusedBorderColor = Color(0x33FFFFFF),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            newMissionType = when (newMissionType) {
                                MissionType.MAIN -> MissionType.OPTIONAL
                                MissionType.OPTIONAL -> MissionType.SECRET
                                MissionType.SECRET -> MissionType.MAIN
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF241317))
                    ) {
                        Text(newMissionType.label, fontSize = 11.sp, color = newMissionType.color)
                    }
                    Button(
                        onClick = {
                            if (newMissionTitle.isNotBlank()) {
                                missions = listOf(
                                    MissionItem(
                                        id = "m_${System.currentTimeMillis()}",
                                        title = newMissionTitle.trim(),
                                        type = newMissionType,
                                        region = newMissionRegion,
                                        xRatio = (0.22f..0.80f).random(),
                                        yRatio = (0.18f..0.82f).random()
                                    )
                                ) + missions
                                newMissionTitle = ""
                                persist()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2E4C))
                    ) {
                        Text("+", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Liste des missions + preuves photo
                val displayedMissions = missions.filter { selectedFilter == null || it.type == selectedFilter }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 68.dp)
                ) {
                    items(displayedMissions, key = { it.id }) { m ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = glassBorder,
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(glassBg)
                                    .padding(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = m.done,
                                        onCheckedChange = { checked ->
                                            missions = missions.map { if (it.id == m.id) it.copy(done = checked) else it }
                                            persist()
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = Color(0xFFFF2E4C),
                                            uncheckedColor = Color(0xFF8C8185)
                                        )
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = m.title,
                                            color = if (m.done) Color(0xFF988E92) else Color.White,
                                            textDecoration = if (m.done) TextDecoration.LineThrough else TextDecoration.None,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${m.type.label} • ${m.region}",
                                            color = m.type.color,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Spacer(Modifier.height(4.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            activeProofMissionId = m.id
                                            cameraLauncher.launch(null)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B1218)),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text("📷 Photo", fontSize = 11.sp, color = Color.White)
                                    }
                                    Button(
                                        onClick = {
                                            activeProofMissionId = m.id
                                            proofPickerLauncher.launch("image/*")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF221519)),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text("🖼️ Capture", fontSize = 11.sp, color = Color.White)
                                    }
                                    m.proofBase64?.let { b64 ->
                                        val bmp = remember(b64) { base64ToBitmap(b64) }
                                        bmp?.let {
                                            Button(
                                                onClick = { previewBitmap = it },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15291E)),
                                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                                            ) {
                                                Text("Preuve ✓", fontSize = 11.sp, color = Color(0xFF4ADE80))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Onglet Codes de triche (débloqués à 100% des missions principales)
                if (!isGameFinished) {
                    Card(
                        shape = glassCardShape,
                        border = glassBorder,
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Text(
                            text = "🔒 Termine toutes les missions Principales ($mainDoneCount/${mainMissions.size}) pour débloquer les codes de triche.",
                            color = Color(0xFFFF758F),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(glassBg)
                                .padding(16.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newCheatEffect,
                            onValueChange = { newCheatEffect = it },
                            placeholder = { Text("Effet", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newCheatCode,
                            onValueChange = { newCheatCode = it },
                            placeholder = { Text("Code", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (newCheatEffect.isNotBlank() && newCheatCode.isNotBlank()) {
                                    cheats = listOf(
                                        CheatItem("c_${System.currentTimeMillis()}", newCheatEffect.trim(), newCheatCode.trim())
                                    ) + cheats
                                    newCheatEffect = ""
                                    newCheatCode = ""
                                    persist()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2E4C))
                        ) {
                            Text("+", fontSize = 14.sp)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 68.dp)
                    ) {
                        items(cheats, key = { it.id }) { c ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = glassBorder,
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(glassBg)
                                        .padding(12.dp)
                                ) {
                                    Text(c.effect, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(c.code, color = Color(0xFFFF6B81), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Barre de navigation flottante en bas inspirée de l'image
        Surface(
            color = Color(0xE6140E11),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, Color(0x33FFFFFF)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .height(60.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTransformGestures { _, _, _, _ -> }
                    }
                ) {
                    Button(
                        onClick = { selectedTab = 0 },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🗺️", fontSize = 16.sp)
                            Text(
                                "Carte",
                                fontSize = 10.sp,
                                color = if (selectedTab == 0) Color(0xFFFF2E4C) else Color(0xFF9C9296),
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Button(
                    onClick = { selectedTab = 1 },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isGameFinished) "🔓" else "🔒", fontSize = 16.sp)
                        Text(
                            "Cheats",
                            fontSize = 10.sp,
                            color = if (selectedTab == 1) Color(0xFFFF2E4C) else Color(0xFF9C9296),
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }

    previewBitmap?.let { bmp ->
        AlertDialog(
            onDismissRequest = { previewBitmap = null },
            confirmButton = {
                Button(
                    onClick = { previewBitmap = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF2E4C))
                ) { Text("Fermer") }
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
