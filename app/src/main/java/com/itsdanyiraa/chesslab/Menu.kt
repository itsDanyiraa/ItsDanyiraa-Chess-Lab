package com.itsdanyiraa.chesslab

import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
fun App() {
    val prefs = LocalContext.current.getSharedPreferences("game", 0)
    var screen by rememberSaveable { mutableStateOf("menu") }
    var choice by rememberSaveable { mutableStateOf(2) }
    var manual by remember { mutableStateOf(prefs.getInt("manual", prefs.getInt("level", 2))) }
    var adaptive by remember { mutableStateOf(prefs.getBoolean("adaptive", true)) }
    val level = manual
    val rating = prefs.getInt("rating", 300)

    fun start(ai: Boolean, fresh: Boolean) {
        val edit = prefs.edit().putBoolean("ai", ai)
        if (fresh) edit.remove("history").remove("redo").remove("resigned").remove("marks").putString("savedMoves", "")
            .putBoolean("white", if (choice == 2) kotlin.random.Random.nextBoolean() else choice == 0).putInt("level", level)
            .putBoolean("adaptiveGame", ai && adaptive)
            .putInt("gameElo", if (ai && adaptive) rating else 0).putInt("manual", manual)
        edit.apply()
        screen = if (ai) "ai" else "local"
    }
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(screen) {
        if (screen == "menu") kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { autoBackup(appContext) }
        }
    }
    BackHandler(screen != "menu") { screen = "menu" }
    Box(Modifier.fillMaxSize().background(
        if (screen == "menu") Brush.verticalGradient(listOf(Night, Color(0xFF150B2B), Night))
        else Brush.verticalGradient(listOf(Color(0xFF151A3A), Color(0xFF2A1650), Color(0xFF0B0D1A))))) {
        if (screen == "backup") BackupScreen { screen = "settings" }
        else if (screen == "settings") SettingsScreen({ screen = "menu" }, { screen = "backup" }, { screen = "licenses" }, { screen = "changelog" })
        else if (screen == "changelog") ChangelogScreen { screen = "settings" }
        else if (screen == "puzzles") PuzzleScreen { screen = "menu" }
        else if (screen == "profile") ProfileScreen { screen = "menu" }
        else if (screen == "review") ReviewScreen { screen = "menu" }
        else if (screen == "licenses") LicensesScreen { screen = "settings" }
        else if (screen == "arena") ArenaScreen { screen = "menu" }
        else if (screen == "endgame") EndgameScreen { screen = "menu" }
        else if (screen != "menu") GameScreen(screen == "ai", { screen = "review" }) { screen = "menu" }
        else {
            val fade = remember { Animatable(0f) }
            LaunchedEffect(Unit) { fade.animateTo(1f, tween(450)) }
            val glow by rememberInfiniteTransition(label = "glow").animateFloat(0.35f, 1f,
                infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "edge")
            val provisional = prefs.getInt("ratedGames", 0) < PROVISIONAL_GAMES
            // Only an unfinished game can be resumed. The saved data itself is left alone.
            val resumable = remember {
                val moves = prefs.getString("history", "")!!.split(" ").filter { it.isNotEmpty() }
                prefs.getString("resigned", "").isNullOrEmpty() && moves.isNotEmpty() &&
                    runCatching { !isOver(boardOf(moves)) }.getOrDefault(false)
            }
            Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                .graphicsLayer { alpha = fade.value }.padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("CT Chess Lab", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        Text("One Mind. Many Worlds.\nChery Tina Chess Lab by ItsDanyiraa Studio", style = MaterialTheme.typography.bodySmall, color = Lilac)
                    }
                    FilledTonalButton(onClick = { screen = "profile" }) { Text("\u265F Profile") }
                    }
                    Hero()
                    Row(Modifier.fillMaxWidth()) {
                        Stat("Your rating" + if (provisional) " (provisional)" else "", "$rating", Modifier.weight(1f))
                        if (adaptive) Stat("Tina's matched strength", "$rating", Modifier.weight(1f))
                        else Stat("Tina plays", Level.entries[level].label, Modifier.weight(1f))
                    }
                    if (resumable)
                        Tile("Continue saved game", Modifier.fillMaxWidth()) { start(prefs.getBoolean("ai", false), false) }
                    Button(onClick = { start(true, true) }, shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.dp, Lilac.copy(alpha = glow)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)) {
                        Text("\u265E  Play vs Chery Tina", style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Mode", if (adaptive) "Adaptive" else "Manual", Modifier.weight(1f)) {
                            adaptive = !adaptive; prefs.edit().putBoolean("adaptive", adaptive).apply()
                        }
                        if (!adaptive) Choice("Difficulty", Level.entries[manual].label.substringBefore(" ("),
                            Modifier.weight(1f)) {
                            manual = (manual + 1) % Level.entries.size
                            prefs.edit().putInt("manual", manual).apply()
                        }
                        Choice("You play", listOf("White", "Black", "Random")[choice], Modifier.weight(1f)) {
                            choice = (choice + 1) % 3
                        }
                    }
                    Tile("\u265F\uFE0E  Local 2 players / Free practice", Modifier.fillMaxWidth()) { start(false, true) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile(if (prefs.contains("arenaSaved")) "Tina's Arena \u00b7 continue match" else "Tina's Arena", Modifier.weight(1f)) { screen = "arena" }
                        Tile("Endgame training", Modifier.weight(1f)) { screen = "endgame" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile("Saved games & review", Modifier.weight(1f)) { screen = "review" }
                        Tile("Puzzles from my mistakes", Modifier.weight(1f)) { screen = "puzzles" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tile("Settings", Modifier.weight(1f)) { screen = "settings" }
                    }
                }
            }
        }
    }
}

private val Night = Color(0xFF07040F)
private val Panel = Color(0xFF130C24)
private val Lilac = Color(0xFFC9A6FF)

/** The existing portrait, large, fading into the menu background. */
@Composable
private fun Hero() {
    val image = load(LocalContext.current, "chery_tina.png")
    Box(Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * 0.36f).coerceIn(180f, 300f).dp).clip(RoundedCornerShape(24.dp))) {
        if (image != null) Image(image, "Chery Tina", Modifier.fillMaxSize(),
            contentScale = if (LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }) ContentScale.Fit else ContentScale.Crop,
            alignment = Alignment.TopCenter)
        else Box(Modifier.align(Alignment.Center)) { Portrait(200) }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(0.65f to Color.Transparent, 1f to Night)))
        Text("Chery Tina", Modifier.align(Alignment.BottomStart).padding(14.dp),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun Stat(name: String, value: String, modifier: Modifier) = Column(modifier.padding(end = 8.dp)) {
    Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
    Text(name, style = MaterialTheme.typography.bodySmall, color = Lilac)
}

/** A setting that cycles when tapped. */
@Composable
private fun Choice(name: String, value: String, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier.heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp), color = Panel) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = MaterialTheme.typography.labelSmall, color = Lilac)
            Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, textAlign = TextAlign.Center)
        }
    }

@Composable
private fun Tile(label: String, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier.heightIn(min = 60.dp), shape = RoundedCornerShape(14.dp), color = Panel,
        border = BorderStroke(1.dp, Lilac.copy(alpha = 0.18f))) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = Color.White, textAlign = TextAlign.Center)
        }
    }
