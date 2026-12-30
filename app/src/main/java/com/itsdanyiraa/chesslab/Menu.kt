package com.itsdanyiraa.chesslab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.dp

private val portraits = HashMap<String, ImageBitmap?>()

private fun load(context: android.content.Context, name: String): ImageBitmap? {
    // Missing files are cached too, so they are only looked for once.
    if (name !in portraits) portraits[name] = runCatching {
        context.assets.open(name).use { BitmapFactory.decodeStream(it).asImageBitmap() }
    }.getOrNull()
    return portraits[name]
}

/** Uses assets/chery_tina_<mood>.png when you add one, otherwise chery_tina.png. */
@Composable
fun Portrait(size: Int, mood: String = "") {
    val context = LocalContext.current
    val image = load(context, "chery_tina_${mood.lowercase()}.png") ?: load(context, "chery_tina.png")
    androidx.compose.animation.Crossfade(image, label = "face") {
        if (it != null) Image(it, "Chery Tina $mood", Modifier.size(size.dp), contentScale = ContentScale.Fit)
        else Box(Modifier.size(size.dp).background(Color(0xFF3B1470), CircleShape), contentAlignment = Alignment.Center) {
            Text("CT", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RowScope.Tile(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 8.dp)) { Text(label, maxLines = 1) }

/** The key art, faded into the background at the bottom. */
@Composable
private fun Hero() {
    val context = LocalContext.current
    val image = remember { load(context, "tina_hero.jpg") }
    if (image != null) Box(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1.15f)
        .clip(RoundedCornerShape(24.dp))) {
        Image(image, "Chery Tina", Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0.7f to Color.Transparent, 1f to Color(0xFF1D123C))))
    } else Portrait(160)
}

@Composable
fun App() {
    val prefs = LocalContext.current.getSharedPreferences("game", 0)
    var screen by remember { mutableStateOf("menu") }
    var choice by remember { mutableStateOf(2) }
    var manual by remember { mutableStateOf(prefs.getInt("manual", prefs.getInt("level", 2))) }
    var adaptive by remember { mutableStateOf(prefs.getBoolean("adaptive", true)) }
    val level = manual
    val rating = prefs.getInt("rating", 1000)

    fun start(ai: Boolean, fresh: Boolean) {
        val edit = prefs.edit().putBoolean("ai", ai)
        if (fresh) edit.remove("history").remove("redo").remove("resigned").remove("marks")
            .putBoolean("white", if (choice == 2) kotlin.random.Random.nextBoolean() else choice == 0).putInt("level", level)
            .putBoolean("adaptiveGame", ai && adaptive)
            .putInt("gameElo", if (ai && adaptive) rating else 0).putInt("manual", manual)
        edit.apply()
        screen = if (ai) "ai" else "local"
    }
    BackHandler(screen != "menu") { screen = "menu" }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF151A3A), Color(0xFF2A1650), Color(0xFF0B0D1A))))) {
        if (screen == "backup") BackupScreen { screen = "menu" }
        else if (screen == "puzzles") PuzzleScreen { screen = "menu" }
        else if (screen == "profile") ProfileScreen { screen = "menu" }
        else if (screen == "review") ReviewScreen { screen = "menu" }
        else if (screen != "menu") GameScreen(screen == "ai") { screen = "menu" }
        else Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hero()
            Text("ItsDanyiraa Chess Lab", style = MaterialTheme.typography.headlineMedium)
            Text("One Mind. Many Worlds.", color = MaterialTheme.colorScheme.primary)
            Text(if (adaptive) "Your rating $rating" +
                (if (prefs.getInt("ratedGames", 0) < PROVISIONAL_GAMES) " (Provisional)" else "") +
                ". Tina matches you."
                else "Manual: ${Level.entries[level].label}")
            Button(onClick = { start(true, true) }, Modifier.fillMaxWidth().height(60.dp)) {
                Text("\u25B6  Play vs Chery Tina", style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(if (adaptive) "Adaptive" else "Manual Elo") {
                    adaptive = !adaptive; prefs.edit().putBoolean("adaptive", adaptive).apply()
                }
                Tile("Play: ${listOf("White", "Black", "Random")[choice]}") { choice = (choice + 1) % 3 }
            }
            if (!adaptive) OutlinedButton(onClick = {
                manual = (manual + 1) % Level.entries.size
                prefs.edit().putInt("manual", manual).apply()
            }, Modifier.fillMaxWidth()) { Text("Difficulty: ${Level.entries[manual].label}") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Local 2 Players") { start(false, true) }
                Tile("Games & Analysis") { screen = "review" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Puzzles") { screen = "puzzles" }
                Tile("Profile & Rivalry") { screen = "profile" }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Backup & Restore") { screen = "backup" }
            }
            if (!prefs.getString("history", "").isNullOrEmpty())
                TextButton(onClick = { start(prefs.getBoolean("ai", false), false) }) { Text("Continue saved game") }
        }
    }
}
