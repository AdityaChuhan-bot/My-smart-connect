package data.network

import java.io.File

sealed class Message {
    abstract fun toJson(): String
    
    data class DeviceInfo(
        val deviceName: String,
        val ip: String,
        val port: Int
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"DEVICE_INFO",""")
            append(""""deviceName":"$deviceName",""")
            append(""""ip":"$ip",""")
            append(""""port":$port}""")
        }

        companion object {
            fun fromJson(json: String): DeviceInfo {
                val deviceName = extractJsonString(json, "deviceName")
                val ip = extractJsonString(json, "ip")
                val port = extractJsonInt(json, "port")
                return DeviceInfo(deviceName, ip, port)
            }
        }
    }

    data class TransferRequest(
        val fileName: String,
        val fileSize: Long,
        val fileHash: String = ""
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"TRANSFER_REQUEST",""")
            append(""""fileName":"$fileName",""")
            append(""""fileSize":$fileSize,""")
            append(""""fileHash":"$fileHash"}""")
        }

        companion object {
            fun fromJson(json: String): TransferRequest {
                val fileName = extractJsonString(json, "fileName")
                val fileSize = extractJsonLong(json, "fileSize")
                val fileHash = extractJsonString(json, "fileHash", defaultValue = "")
                return TransferRequest(fileName, fileSize, fileHash)
            }
        }
    }

    data class TransferProgress(
        val bytesSent: Long,
        val bytesTotal: Long,
        val speed: Long = 0
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"TRANSFER_PROGRESS",""")
            append(""""bytesSent":$bytesSent,""")
            append(""""bytesTotal":$bytesTotal,""")
            append(""""speed":$speed}""")
        }

        companion object {
            fun fromJson(json: String): TransferProgress {
                val bytesSent = extractJsonLong(json, "bytesSent")
                val bytesTotal = extractJsonLong(json, "bytesTotal")
                val speed = extractJsonLong(json, "speed", defaultValue = 0)
                return TransferProgress(bytesSent, bytesTotal, speed)
            }
        }
    }

    data class TransferComplete(
        val fileName: String,
        val success: Boolean,
        val errorMessage: String = ""
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"TRANSFER_COMPLETE",""")
            append(""""fileName":"$fileName",""")
            append(""""success":$success,""")
            append(""""errorMessage":"$errorMessage"}""")
        }

        companion object {
            fun fromJson(json: String): TransferComplete {
                val fileName = extractJsonString(json, "fileName")
                val success = extractJsonBoolean(json, "success")
                val errorMessage = extractJsonString(json, "errorMessage", defaultValue = "")
                return TransferComplete(fileName, success, errorMessage)
            }
        }
    }

    data class RemoteCommand(
        val action: String,
        val parameter: String = ""
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"REMOTE_COMMAND",""")
            append(""""action":"$action",""")
            append(""""parameter":"$parameter"}""")
        }

        companion object {
            fun fromJson(json: String): RemoteCommand {
                val action = extractJsonString(json, "action")
                val parameter = extractJsonString(json, "parameter", defaultValue = "")
                return RemoteCommand(action, parameter)
            }
        }
    }

    data class TransferCancel(
        val fileName: String,
        val reason: String = ""
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"TRANSFER_CANCEL",""")
            append(""""fileName":"$fileName",""")
            append(""""reason":"$reason"}""")
        }

        companion object {
            fun fromJson(json: String): TransferCancel {
                val fileName = extractJsonString(json, "fileName")
                val reason = extractJsonString(json, "reason", defaultValue = "")
                return TransferCancel(fileName, reason)
            }
        }
    }

    data class Ack(
        val success: Boolean,
        val message: String = ""
    ) : Message() {
        override fun toJson(): String = buildString {
            append("""{"type":"ACK",""")
            append(""""success":$success,""")
            append(""""message":"$message"}""")
        }

        companion object {
            fun fromJson(json: String): Ack {
                val success = extractJsonBoolean(json, "success")
                val message = extractJsonString(json, "message", defaultValue = "")
                return Ack(success, message)
            }
        }
    }

    companion object {
        fun fromJson(json: String): Message? {
            return try {
                val type = extractJsonString(json, "type")
                when (type) {
                    "DEVICE_INFO" -> DeviceInfo.fromJson(json)
                    "TRANSFER_REQUEST" -> TransferRequest.fromJson(json)
                    "TRANSFER_PROGRESS" -> TransferProgress.fromJson(json)
                    "TRANSFER_COMPLETE" -> TransferComplete.fromJson(json)
                    "REMOTE_COMMAND" -> RemoteCommand.fromJson(json)
                    "TRANSFER_CANCEL" -> TransferCancel.fromJson(json)
                    "ACK" -> Ack.fromJson(json)
                    else -> {
                        println("[TransferProtocol] Unknown message type: $type")
                        null
                    }
                }
            } catch (e: Exception) {
                System.err.println("[TransferProtocol] Error parsing JSON: ${e.message}")
                null
            }
        }

        private fun extractJsonString(json: String, key: String, defaultValue: String = ""): String {
            return try {
                val pattern = """"$key"\s*:\s*"([^"]*)"""".toRegex()
                pattern.find(json)?.groupValues?.get(1) ?: defaultValue
            } catch (e: Exception) {
                defaultValue
            }
        }

        private fun extractJsonInt(json: String, key: String, defaultValue: Int = 0): Int {
            return try {
                val pattern = """"$key"\s*:\s*(\d+)""".toRegex()
                pattern.find(json)?.groupValues?.get(1)?.toIntOrNull() ?: defaultValue
            } catch (e: Exception) {
                defaultValue
            }
        }

        private fun extractJsonLong(json: String, key: String, defaultValue: Long = 0L): Long {
            return try {
                val pattern = """"$key"\s*:\s*(\d+)""".toRegex()
                pattern.find(json)?.groupValues?.get(1)?.toLongOrNull() ?: defaultValue
            } catch (e: Exception) {
                defaultValue
            }
        }

        private fun extractJsonBoolean(json: String, key: String, defaultValue: Boolean = false): Boolean {
            return try {
                val pattern = """"$key"\s*:\s*(true|false)""".toRegex()
                pattern.find(json)?.groupValues?.get(1)?.toBoolean() ?: defaultValue
            } catch (e: Exception) {
                defaultValue
            }
        }
    }
}
