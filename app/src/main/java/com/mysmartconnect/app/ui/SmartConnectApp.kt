package com.mysmartconnect.app.ui

import android.content.Context
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mysmartconnect.app.model.DeviceInfo
import com.mysmartconnect.app.model.RemoteCommand
import kotlinx.coroutines.launch

@Composable
fun SmartConnectApp(
    viewModel: MainViewModel,
    permissionsGranted: Boolean,
    onRequestPermissions: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var appPackageName by remember { mutableStateOf("") }

    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage.isNotBlank()) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(uiState.statusMessage)
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.sendFile(it, context.contentResolver) }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(title = { Text("MySmartConnect") })
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { padding ->
            if (!permissionsGranted) {
                Column(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Please grant camera and nearby Wi-Fi permissions to discover devices and use remote controls.")
                    TextButton(onClick = onRequestPermissions) { Text("Grant Permissions") }
                }
                return@Scaffold
            }

            when (uiState.currentScreen) {
                Screen.Discovery -> DiscoveryScreen(
                    devices = uiState.discoveredDevices,
                    connectedDevice = uiState.connectedDevice,
                    connectionState = uiState.connectionState,
                    onConnect = viewModel::connectTo,
                    onDisconnect = viewModel::disconnect,
                    onNavigate = viewModel::selectScreen,
                    modifier = Modifier.padding(padding)
                )
                Screen.Transfer -> FileTransferScreen(
                    transferEvent = uiState.transferEvent,
                    onPickFile = { filePicker.launch(arrayOf("*/*")) },
                    onNavigate = viewModel::selectScreen,
                    modifier = Modifier.padding(padding)
                )
                Screen.Remote -> RemoteControlScreen(
                    onCommand = viewModel::sendCommand,
                    packageName = appPackageName,
                    onPackageChange = { appPackageName = it },
                    onNavigate = viewModel::selectScreen,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
}
