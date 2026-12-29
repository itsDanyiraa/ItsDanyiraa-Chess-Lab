package com.itsdanyiraa.chesslab

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable
fun SoundSettings() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sound", 0) }
    var mute by remember { mutableStateOf(prefs.getBoolean("mute", false)) }
    var master by remember { mutableStateOf(prefs.getFloat("master", 0.8f)) }
    var effects by remember { mutableStateOf(prefs.getFloat("effects", 1f)) }
    TextButton(onClick = { mute = !mute; prefs.edit().putBoolean("mute", mute).apply() }) {
        Text("Sound: " + if (mute) "Muted" else "On")
    }
    Text("Master volume ${(master * 100).toInt()}%")
    Slider(master, { master = it; prefs.edit().putFloat("master", it).apply() }, enabled = !mute)
    Text("Effects volume ${(effects * 100).toInt()}%")
    Slider(effects, { effects = it; prefs.edit().putFloat("effects", it).apply() }, enabled = !mute)
}
