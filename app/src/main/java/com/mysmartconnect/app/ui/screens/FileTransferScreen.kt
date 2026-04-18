package com.mysmartconnect.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mysmartconnect.app.model.TransferEvent
import com.mysmartconnect.app.ui.Screen

@Composable
fun FileTransferScreen(
    transferEvent: TransferEvent?,
    onPickFile: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("File Transfer", style = MaterialTheme.typography.titleLarge)
            Text("Select a file from storage to share over the local LAN.")
            Button(onClick = onPickFile) { Text("Pick a File") }
            transferEvent?.let {
                Text("${it.message}")
                val progress = if (it.totalBytes > 0) it.bytesTransferred.toFloat() / it.totalBytes else 0f
                LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                Text("${it.bytesTransferred}/${it.totalBytes} bytes • ${it.speedText}")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onNavigate(Screen.Discovery) }) { Text("Back") }
                Button(onClick = { onNavigate(Screen.Remote) }) { Text("Remote Panel") }
            }
        }
    }
}
