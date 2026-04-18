package com.mysmartconnect.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mysmartconnect.app.model.DeviceInfo
import com.mysmartconnect.app.ui.Screen

@Composable
fun DiscoveryScreen(
    devices: List<DeviceInfo>,
    connectedDevice: DeviceInfo?,
    connectionState: String,
    onConnect: (DeviceInfo) -> Unit,
    onDisconnect: () -> Unit,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(text = "Nearby devices", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(12.dp))
            if (devices.isEmpty()) {
                Text("No devices found yet. Make sure both devices are on the same Wi-Fi network.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(devices) { device ->
                        Card(modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConnect(device) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(device.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(device.ip, style = MaterialTheme.typography.bodySmall)
                                Text("Port: ${device.port}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text("Connection status: $connectionState")
            connectedDevice?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Connected to: ${it.displayName}")
                Button(onClick = onDisconnect, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Disconnect")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(Screen.Transfer) }) { Text("File Transfer") }
                Button(onClick = { onNavigate(Screen.Remote) }) { Text("Remote Control") }
            }
        }
    }
}
