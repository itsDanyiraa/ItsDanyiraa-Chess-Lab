package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("\u2190 Settings") }
        Text("Change Log", style = MaterialTheme.typography.headlineSmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(releases) { release ->
                Surface(Modifier.fillMaxWidth(), color = BrandPanel,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Version ${release.version}", style = MaterialTheme.typography.titleMedium)
                        Text(release.date, style = MaterialTheme.typography.labelSmall, color = BrandLilac)
                        release.sections().forEach { (title, lines) ->
                            Text(title, style = MaterialTheme.typography.titleSmall, color = BrandLilac)
                            lines.forEach { Text("\u2022 $it", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    }
}
