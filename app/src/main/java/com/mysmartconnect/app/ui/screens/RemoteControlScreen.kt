package com.mysmartconnect.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mysmartconnect.app.model.RemoteCommand
import com.mysmartconnect.app.ui.Screen

@Composable
fun RemoteControlScreen(
    onCommand: (RemoteCommand) -> Unit,
    packageName: String,
    onPackageChange: (String) -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Remote Control", style = MaterialTheme.typography.titleLarge)
            Text("Use media and device actions safely over the local network.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onCommand(RemoteCommand("PLAY_PAUSE")) }) { Text("Play/Pause") }
                Button(onClick = { onCommand(RemoteCommand("VOLUME_UP")) }) { Text("Volume +") }
                Button(onClick = { onCommand(RemoteCommand("VOLUME_DOWN")) }) { Text("Volume -") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onCommand(RemoteCommand("TOGGLE_FLASHLIGHT")) }) { Text("Flashlight") }
                Button(onClick = { onCommand(RemoteCommand("VIBRATE")) }) { Text("Vibrate") }
            }
            OutlinedTextField(
                value = packageName,
                onValueChange = onPackageChange,
                label = { Text("App package name") },
                placeholder = { Text("com.example.myapp") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { onCommand(RemoteCommand("OPEN_APP", packageName)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open App")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onNavigate(Screen.Discovery) }) { Text("Discovery") }
                Button(onClick = { onNavigate(Screen.Transfer) }) { Text("File Transfer") }
            }
        }
    }
}
