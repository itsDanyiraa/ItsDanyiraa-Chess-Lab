package com.itsdanyiraa.chesslab

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val names = listOf("games.txt", "puzzles.txt")

private fun currentData(context: Context) = Backup(
    listOf("game", "sound").associateWith { store ->
        context.getSharedPreferences(store, 0).all.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
    },
    names.map { java.io.File(context.filesDir, it) }.filter { it.exists() }.associate { it.name to it.readText() } +
        java.io.File(context.filesDir, "analysis").listFiles().orEmpty()
            .filter { it.name.matches(Regex("\\d+\\.txt")) }
            .associate { "analysis/${it.name}" to it.readText() })

private fun restore(context: Context, backup: Backup) {
    names.forEach { name ->
        val file = java.io.File(context.filesDir, name)
        backup.files[name]?.let { writeSafely(file, it) } ?: file.delete()
    }
    backup.files.filterKeys { it.startsWith("analysis/") }.forEach { (name, text) ->
        writeSafely(java.io.File(context.filesDir, name), text)
    }
    listOf("game", "sound").forEach { store ->
        val edit = context.getSharedPreferences(store, 0).edit().clear()
        backup.prefs[store].orEmpty().forEach { (key, value) ->
            when (value) {
                is Int -> edit.putInt(key, value)
                is Boolean -> edit.putBoolean(key, value)
                is Float -> edit.putFloat(key, value)
                is Long -> edit.putLong(key, value)
                else -> edit.putString(key, value.toString())
            }
        }
        edit.commit()
    }
    // Start a new automatic copy from the restored data, keeping the old one beside it.
    val auto = autoFile(context)
    if (auto.exists()) auto.renameTo(java.io.File(auto.path + ".before-restore"))
}

@Composable
fun BackupScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Backup?>(null) }
    val safety = java.io.File(context.filesDir, "before-restore.bak")
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) message = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use {
                it.write(encodeBackup(currentData(context)).toByteArray())
            }
            "Backup saved."
        }.getOrDefault("The backup could not be saved.")
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pending = runCatching {
                context.contentResolver.openInputStream(uri)!!.use { decodeBackup(String(it.readBytes())) }
            }.getOrNull()
            message = if (pending == null) "That file is damaged or is not a Chess Lab backup. Nothing changed." else ""
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        Text("Backup holds your games, puzzles, rating and settings.")
        Button(onClick = { save.launch("chess-lab-backup.txt") }) { Text("Export backup") }
        OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }) { Text("Restore from file") }
        if (safety.exists()) TextButton(onClick = { pending = decodeBackup(safety.readText()) }) {
            Text("Undo last restore")
        }
        val auto = autoFile(context)
        if (auto.exists()) {
            Text("Automatic backup: " + java.text.DateFormat.getDateTimeInstance()
                .format(java.util.Date(auto.lastModified())) + ". It is deleted if you uninstall, so export a file too.")
            OutlinedButton(onClick = {
                pending = decodeBackup(auto.readText())
                if (pending == null) message = "The automatic backup is damaged. Nothing changed."
            }) { Text("Restore automatic backup") }
        } else Text("No automatic backup yet.")
        Text(message)
    }
    pending?.let { backup ->
        val count = backup.files["games.txt"].orEmpty().lines().count { it.isNotEmpty() }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Replace your current data?") },
            text = { Text("Merge keeps what is on this phone and adds what is missing. Replace discards newer games. This backup has $count saved games and rating ${backup.prefs["game"]?.get("rating") ?: 1000}. " +
                "Current data will be replaced; a safety copy is kept.") },
            confirmButton = { TextButton(onClick = {
                message = runCatching {
                    writeSafely(safety, encodeBackup(currentData(context)))
                    restore(context, backup)
                    "Restored. Close and reopen the app."
                }.getOrDefault("Restore failed.")
                pending = null
            }) { Text("Replace") } },
            dismissButton = { Row {
                TextButton(onClick = { pending = null }) { Text("Cancel") }
                TextButton(onClick = {
                    message = runCatching {
                        val now = currentData(context)
                        writeSafely(safety, encodeBackup(now))
                        restore(context, merge(now, backup))
                        "Merged. Your newer data was kept and missing games were added."
                    }.getOrDefault("Merge failed. Your data was saved first: use Undo last restore.")
                    pending = null
                }) { Text("Merge") }
            } })
    }
}

private fun autoFile(context: Context) = java.io.File(context.filesDir, "auto/backup.txt")

/** Writes a checked copy to a temporary file, then swaps it in. */
@Synchronized
fun autoBackup(context: Context) {
    val data = currentData(context)
    val text = encodeBackup(data)
    if (decodeBackup(text) == null) return
    val file = autoFile(context)
    val old = if (file.exists()) decodeBackup(file.readText()) else null
    if (old == data || !safeToReplace(old, data)) return
    file.parentFile?.mkdirs()
    writeSafely(file, text)
}
