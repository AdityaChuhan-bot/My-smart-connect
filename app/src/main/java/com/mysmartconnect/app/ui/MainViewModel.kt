package com.mysmartconnect.app.ui

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mysmartconnect.app.model.DeviceInfo
import com.mysmartconnect.app.model.RemoteCommand
import com.mysmartconnect.app.model.TransferEvent
import com.mysmartconnect.app.network.ConnectionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class Screen {
    Discovery,
    Transfer,
    Remote,
}

data class AppUiState(
    val deviceName: String = "SmartConnect",
    val discoveredDevices: List<DeviceInfo> = emptyList(),
    val connectedDevice: DeviceInfo? = null,
    val connectionState: String = "Disconnected",
    val transferEvent: TransferEvent? = null,
    val statusMessage: String = "Ready",
    val currentScreen: Screen = Screen.Discovery,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ConnectionRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        observeRepository()
    }

    private fun observeRepository() {
        viewModelScope.launch {
            repository.discoveredDevices.collect { list ->
                _uiState.value = _uiState.value.copy(discoveredDevices = list)
            }
        }
        viewModelScope.launch {
            repository.connectedDevice.collect { device ->
                _uiState.value = _uiState.value.copy(connectedDevice = device)
            }
        }
        viewModelScope.launch {
            repository.connectionState.collect { state ->
                _uiState.value = _uiState.value.copy(connectionState = when (state) {
                    is com.mysmartconnect.app.network.ConnectionState.Connected -> "Connected"
                    else -> "Disconnected"
                })
            }
        }
        viewModelScope.launch {
            repository.transferEvent.collect { event ->
                _uiState.value = _uiState.value.copy(transferEvent = event)
            }
        }
        viewModelScope.launch {
            repository.statusMessage.collect { status ->
                _uiState.value = _uiState.value.copy(statusMessage = status)
            }
        }
    }

    fun selectScreen(screen: Screen) {
        _uiState.value = _uiState.value.copy(currentScreen = screen)
    }

    fun connectTo(device: DeviceInfo) {
        repository.connect(device)
    }

    fun disconnect() {
        repository.disconnect()
    }

    fun sendFile(uri: Uri, resolver: ContentResolver) {
        viewModelScope.launch {
            repository.sendFile(uri, resolver)
        }
    }

    fun sendCommand(command: RemoteCommand) {
        repository.sendRemoteCommand(command)
    }

    override fun onCleared() {
        repository.stop()
        super.onCleared()
    }
}
