package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(onMenu: () -> Unit, onBackup: () -> Unit, onLicenses: () -> Unit, onChanges: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        listOf("Backup & restore" to onBackup, "Open source licenses" to onLicenses, "Change Log" to onChanges).forEach { (name, open) ->
            Surface(onClick = open, modifier = Modifier.fillMaxWidth(), color = BrandPanel,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                Text("$name  \u203A", Modifier.padding(18.dp))
            }
        }
    }
}
