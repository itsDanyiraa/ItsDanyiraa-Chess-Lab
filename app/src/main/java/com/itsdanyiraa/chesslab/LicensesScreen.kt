package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun LicensesScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val lines = remember {
        listOf("NOTICES.txt", "GPL-3.0.txt", "Apache-2.0.txt", "Stockfish-AUTHORS.txt").flatMap { name ->
            listOf("", "=== $name ===") + context.assets.open("licenses/$name").bufferedReader().use { it.readLines() }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        LazyColumn { items(lines) { Text(it, style = MaterialTheme.typography.bodySmall) } }
    }
}
