package com.mysmartconnect.app.network

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.mysmartconnect.app.model.DeviceInfo
import com.mysmartconnect.app.model.RemoteCommand
import com.mysmartconnect.app.model.TransferEvent
import com.mysmartconnect.app.service.FileTransferService
import com.mysmartconnect.app.util.FileUtils
import com.mysmartconnect.app.util.NetworkUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

class ConnectionRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val localDeviceName = "SmartConnect-${Build.MODEL ?: "Device"}"
    private val serverSocket = ServerSocket(0).apply { reuseAddress = true }
    private val servicePort = serverSocket.localPort
    private var currentSocket: Socket? = null
    private var receiveJob: Job? = null

    private val _connectedDevice = MutableStateFlow<DeviceInfo?>(null)
    val connectedDevice: StateFlow<DeviceInfo?> = _connectedDevice

    private val _connectionState = MutableStateFlow(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState

    private val _discoveredDevices = MutableStateFlow<List<DeviceInfo>>(emptyList())
    val discoveredDevices: StateFlow<List<DeviceInfo>> = _discoveredDevices

    private val _transferEvent = MutableStateFlow<TransferEvent?>(null)
    val transferEvent: StateFlow<TransferEvent?> = _transferEvent

    private val _statusMessage = MutableStateFlow("Ready")
    val statusMessage: StateFlow<String> = _statusMessage

    private val nsdManager = NsdServiceManager(
        context = context,
        servicePort = servicePort,
        localServiceName = localDeviceName,
        onDeviceFound = { device -> setDiscoveredDevice(device) },
        onError = { message -> postStatus(message) }
    )

    private val serverSocket = ServerSocket(servicePort)
    private val isConnected = AtomicBoolean(false)
    private var flashlightOn = false

    init {
        startServer()
        nsdManager.start()
    }

    fun stop() {
        nsdManager.stop()
        receiveJob?.cancel()
        currentSocket?.close()
        serverSocket.close()
        scope.cancel()
    }

    private fun postStatus(message: String) {
        _statusMessage.value = message
    }

    private fun setDiscoveredDevice(device: DeviceInfo) {
        _discoveredDevices.value = (_discoveredDevices.value + device).distinctBy { it.ip + it.port }
    }

    fun connect(device: DeviceInfo) {
        if (isConnected.get()) return
        scope.launch {
            try {
                postStatus("Connecting to ${device.displayName}...")
                val socket = Socket()
                socket.connect(InetSocketAddress(device.ip, device.port), 7000)
                bindSocket(socket)
                _connectedDevice.value = device
                _connectionState.value = ConnectionState.Connected
                postStatus("Connected to ${device.displayName}")
            } catch (error: Exception) {
                postStatus("Connection failed: ${error.localizedMessage}")
            }
        }
    }

    private fun startServer() {
        scope.launch {
            while (true) {
                try {
                    val socket = serverSocket.accept()
                    bindSocket(socket)
                    _connectionState.value = ConnectionState.Connected
                    _connectedDevice.value = DeviceInfo(localDeviceName, "Incoming", socket.inetAddress.hostAddress ?: "", socket.port)
                    postStatus("Incoming connection from ${socket.inetAddress.hostAddress}")
                } catch (error: Exception) {
                    postStatus("Server accept failed: ${error.localizedMessage}")
                    delay(1000)
                }
            }
        }
    }

    private fun bindSocket(socket: Socket) {
        currentSocket?.close()
        currentSocket = socket
        isConnected.set(true)
        receiveJob?.cancel()
        receiveJob = scope.launch {
            receiveLoop(socket)
        }
    }

    fun disconnect() {
        currentSocket?.close()
        currentSocket = null
        isConnected.set(false)
        _connectionState.value = ConnectionState.Disconnected
        _connectedDevice.value = null
        postStatus("Disconnected")
    }

    fun sendRemoteCommand(command: RemoteCommand) {
        scope.launch {
            val message = TransferHeader(
                type = "COMMAND",
                command = command.type,
                payload = command.payload,
            )
            sendHeader(message)
        }
    }

    suspend fun sendFile(uri: Uri, contentResolver: ContentResolver) {
        val socket = currentSocket
        if (socket == null || socket.isClosed) {
            postStatus("No active connection")
            return
        }

        val fileName = FileUtils.getFileName(contentResolver, uri)
        val mimeType = FileUtils.getMimeType(contentResolver, uri)
        val totalBytes = FileUtils.getFileSize(contentResolver, uri)
        if (totalBytes <= 0L) {
            postStatus("Unable to determine file size")
            return
        }

        postStatus("Sending $fileName")
        startForegroundTransferService()

        try {
            val outputStream = socket.getOutputStream()
            val header = TransferHeader(
                type = "FILE",
                fileName = fileName,
                mimeType = mimeType,
                contentLength = totalBytes,
            )
            val headerBytes = TransferProtocol.encodeHeader(header)
            val dataOutput = DataOutputStream(outputStream)
            dataOutput.writeInt(headerBytes.size)
            dataOutput.write(headerBytes)

            contentResolver.openInputStream(uri)?.use { inputStream ->
                transferStream(inputStream, outputStream, fileName, totalBytes)
            }
        } catch (error: Exception) {
            postStatus("Send failed: ${error.localizedMessage}")
        } finally {
            stopForegroundTransferService()
        }
    }

    private suspend fun transferStream(input: InputStream, output: OutputStream, fileName: String, totalBytes: Long) {
        val buffer = ByteArray(64 * 1024)
        var bytesSent = 0L
        var read: Int
        val startTime = System.currentTimeMillis()

        while (input.read(buffer).also { read = it } >= 0) {
            output.write(buffer, 0, read)
            bytesSent += read
            val elapsed = System.currentTimeMillis() - startTime
            val speed = if (elapsed > 0) bytesSent * 1000 / elapsed else bytesSent
            _transferEvent.value = TransferEvent(
                fileName = fileName,
                bytesTransferred = bytesSent,
                totalBytes = totalBytes,
                speedText = formatSpeed(speed),
                message = "Uploading $fileName",
            )
        }

        _transferEvent.value = TransferEvent(fileName, totalBytes, totalBytes, "Done", "Upload complete")
        postStatus("File transfer complete")
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return if (bytesPerSecond >= 1024 * 1024) {
            "${bytesPerSecond / 1024 / 1024} MB/s"
        } else {
            "${bytesPerSecond / 1024} KB/s"
        }
    }

    private suspend fun receiveLoop(socket: Socket) {
        try {
            val inputStream = DataInputStream(socket.getInputStream())
            while (socket.isConnected) {
                val headerLength = inputStream.readInt()
                val headerBytes = ByteArray(headerLength)
                inputStream.readFully(headerBytes)
                val header = TransferProtocol.decodeHeader(headerBytes)
                when (header.type) {
                    "FILE" -> receiveFile(header, inputStream)
                    "COMMAND" -> header.command?.let { performRemoteCommand(it, header.payload) }
                }
            }
        } catch (error: Exception) {
            postStatus("Receive loop ended: ${error.localizedMessage}")
            disconnect()
        }
    }

    private suspend fun receiveFile(header: TransferHeader, inputStream: DataInputStream) {
        val fileName = header.fileName ?: "received_file"
        val mimeType = header.mimeType ?: "application/octet-stream"
        val contentLength = header.contentLength ?: 0L
        val outputUri = FileUtils.createDownloadFile(context, fileName, mimeType)

        if (outputUri == null) {
            postStatus("Unable to create download file")
            return
        }

        context.contentResolver.openOutputStream(outputUri)?.use { output ->
            val buffer = ByteArray(64 * 1024)
            var bytesRead = 0L
            var toRead: Int
            val startTime = System.currentTimeMillis()
            while (bytesRead < contentLength) {
                val remaining = (contentLength - bytesRead).coerceAtMost(buffer.size.toLong()).toInt()
                toRead = inputStream.read(buffer, 0, remaining)
                if (toRead < 0) break
                output.write(buffer, 0, toRead)
                bytesRead += toRead
                val elapsed = System.currentTimeMillis() - startTime
                val speed = if (elapsed > 0) bytesRead * 1000 / elapsed else bytesRead
                _transferEvent.value = TransferEvent(
                    fileName = fileName,
                    bytesTransferred = bytesRead,
                    totalBytes = contentLength,
                    speedText = formatSpeed(speed),
                    message = "Downloading $fileName",
                )
            }
            output.flush()
        }

        MediaScannerConnection.scanFile(context, arrayOf(outputUri.toString()), null, null)
        _transferEvent.value = TransferEvent(fileName, contentLength, contentLength, "Done", "Saved to downloads")
        postStatus("Received $fileName")
    }

    private fun performRemoteCommand(command: String, payload: String?) {
        when (command) {
            "PLAY_PAUSE" -> dispatchMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            "VOLUME_UP" -> adjustVolume(AudioManager.ADJUST_RAISE)
            "VOLUME_DOWN" -> adjustVolume(AudioManager.ADJUST_LOWER)
            "TOGGLE_FLASHLIGHT" -> toggleFlashlight()
            "VIBRATE" -> vibratePhone()
            "OPEN_APP" -> launchApp(payload)
        }
        postStatus("Executed remote command: $command")
    }

    private fun sendHeader(header: TransferHeader) {
        val socket = currentSocket
        if (socket == null || socket.isClosed) {
            postStatus("No connection available")
            return
        }
        try {
            val outputStream = DataOutputStream(socket.getOutputStream())
            val bytes = TransferProtocol.encodeHeader(header)
            outputStream.writeInt(bytes.size)
            outputStream.write(bytes)
            outputStream.flush()
        } catch (error: Exception) {
            postStatus("Send header failed: ${error.localizedMessage}")
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val down = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode)
        val up = android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
    }

    private fun adjustVolume(direction: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun toggleFlashlight() {
        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { cameraManager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            cameraId?.let {
                flashlightOn = !flashlightOn
                cameraManager.setTorchMode(it, flashlightOn)
            }
        } catch (ignored: Exception) {
        }
    }

    private fun vibratePhone() {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(200)
        }
    }

    private fun launchApp(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        }
    }

    private fun startForegroundTransferService() {
        FileTransferService.start(context)
    }

    private fun stopForegroundTransferService() {
        FileTransferService.stop(context)
    }
}

sealed interface ConnectionState {
    object Disconnected : ConnectionState
    object Connected : ConnectionState
}
