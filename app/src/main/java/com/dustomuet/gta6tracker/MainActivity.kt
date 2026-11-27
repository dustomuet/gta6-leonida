package com.dustomuet.gta6tracker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.ByteArrayOutputStream

private const val IGN_LEONIDA_MAP_URL = "https://www.ign.com/maps/gta-6/leonida"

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
    val proofBase64: String? = null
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun IgnLeonidaMapWebView(url: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#070709"))
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
                loadUrl(url)
            }
        }
    )
}

@Composable
fun DustLeonidaApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dusto_leonida_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    val defaultMissions = remember {
        listOf(
            MissionItem("m1", "Port Gellhorn & Starlet Motel", MissionType.MAIN, "Port Gellhorn"),
            MissionItem("m2", "Key Lento & Leonida Keys", MissionType.MAIN, "Leonida Keys"),
            MissionItem("m3", "Marais des Grassrivers", MissionType.MAIN, "Grassrivers"),
            MissionItem("m4", "Vice City • Little Cuba & VC Port", MissionType.MAIN, "Vice City"),
            MissionItem("m5", "Mount Kalaga National Park", MissionType.MAIN, "Mount Kalaga"),
            MissionItem("o1", "Ocean Beach & Washington Beach", MissionType.OPTIONAL, "Vice City"),
            MissionItem("o2", "Gellhorn Raceway", MissionType.OPTIONAL, "Port Gellhorn"),
            MissionItem("o3", "Boone Speedway • Ambrosia", MissionType.OPTIONAL, "Ambrosia"),
            MissionItem("s1", "Kalaga Lookout • Mount Kalaga", MissionType.SECRET, "Mount Kalaga"),
            MissionItem("s2", "Pelican Valley • Grassrivers", MissionType.SECRET, "Grassrivers")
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

    var activeProofMissionId by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Map IGN, 1 = Missions, 2 = Cheats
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
            // En-tête DUSTØ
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
                            Text("🎮", fontSize = 22.sp)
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
                            text = "IGN Leonida Map • $completionPercent%",
                            color = Color(0xFFB3A8AC),
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    color = Color(0x26FF2E4C),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0x55FF4D6D)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$completionPercent%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    Card(
                        shape = glassCardShape,
                        border = glassBorder,
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 68.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF070709))
                        ) {
                            IgnLeonidaMapWebView(
                                url = IGN_LEONIDA_MAP_URL,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                1 -> {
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

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newMissionTitle,
                            onValueChange = { newMissionTitle = it },
                            placeholder = { Text("Nouvelle mission...", fontSize = 12.sp, color = Color(0xFF8C8185)) },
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
                                            region = newMissionRegion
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
                }

                else -> {
                    if (!isGameFinished) {
                        Card(
                            shape = glassCardShape,
                            border = glassBorder,
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            modifier = Modifier.padding(bottom = 68.dp)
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
        }

        // Barre flottante en bas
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
                Button(
                    onClick = { selectedTab = 0 },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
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

                Button(
                    onClick = { selectedTab = 1 },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📋", fontSize = 16.sp)
                        Text(
                            "Missions",
                            fontSize = 10.sp,
                            color = if (selectedTab == 1) Color(0xFFFF2E4C) else Color(0xFF9C9296),
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                Button(
                    onClick = { selectedTab = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isGameFinished) "🔓" else "🔒", fontSize = 16.sp)
                        Text(
                            "Cheats",
                            fontSize = 10.sp,
                            color = if (selectedTab == 2) Color(0xFFFF2E4C) else Color(0xFF9C9296),
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal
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
