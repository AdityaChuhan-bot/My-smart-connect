package data.network

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Socket

class SocketClient(
    private val ip: String,
    private val port: Int,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO + Job())
) {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null
    private val _messageFlow = MutableSharedFlow<Message>(replay = 0, extraBufferCapacity = 100)
    val messageFlow: Flow<Message> = _messageFlow.asSharedFlow()
    private var readJob: Job? = null
    private var connectionState = ConnectionState.DISCONNECTED

    enum class ConnectionState {
        DISCONNECTED, CONNECTING, CONNECTED, FAILED
    }

    suspend fun connect(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                if (connectionState == ConnectionState.CONNECTED) {
                    println("[SocketClient] Already connected to $ip:$port")
                    return@withContext true
                }

                connectionState = ConnectionState.CONNECTING
                println("[SocketClient] Connecting to $ip:$port")

                socket = Socket(ip, port)
                reader = BufferedReader(InputStreamReader(socket?.inputStream))
                writer = BufferedWriter(OutputStreamWriter(socket?.outputStream))

                connectionState = ConnectionState.CONNECTED
                println("[SocketClient] Connected to $ip:$port")

                startReadingMessages()
                true
            } catch (e: Exception) {
                System.err.println("[SocketClient] Connection failed: ${e.message}")
                connectionState = ConnectionState.FAILED
                disconnect()
                false
            }
        }
    }

    private fun startReadingMessages() {
        readJob = scope.launch {
            try {
                while (isActive && socket?.isConnected == true) {
                    val line = reader?.readLine() ?: continue
                    if (line.isNotEmpty()) {
                        val message = Message.fromJson(line)
                        if (message != null) {
                            _messageFlow.emit(message)
                        }
                    }
                }
            } catch (e: Exception) {
                System.err.println("[SocketClient] Error reading messages: ${e.message}")
            } finally {
                disconnect()
            }
        }
    }

    suspend fun sendMessage(message: Message): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                if (connectionState != ConnectionState.CONNECTED || socket?.isConnected != true) {
                    System.err.println("[SocketClient] Not connected, cannot send message")
                    return@withContext false
                }

                writer?.apply {
                    write(message.toJson())
                    newLine()
                    flush()
                }
                true
            } catch (e: Exception) {
                System.err.println("[SocketClient] Error sending message: ${e.message}")
                disconnect()
                false
            }
        }
    }

    fun disconnect() {
        scope.launch(Dispatchers.IO) {
            try {
                println("[SocketClient] Disconnecting from $ip:$port")
                readJob?.cancel()
                reader?.close()
                writer?.close()
                socket?.close()
                connectionState = ConnectionState.DISCONNECTED
            } catch (e: Exception) {
                System.err.println("[SocketClient] Error disconnecting: ${e.message}")
            }
        }
    }

    fun isConnected(): Boolean = connectionState == ConnectionState.CONNECTED && socket?.isConnected == true

    fun getState(): ConnectionState = connectionState
}
