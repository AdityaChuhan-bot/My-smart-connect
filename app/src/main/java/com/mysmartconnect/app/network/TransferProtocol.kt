package com.mysmartconnect.app.network

import com.google.gson.Gson

internal data class TransferHeader(
    val type: String,
    val fileName: String? = null,
    val mimeType: String? = null,
    val contentLength: Long? = null,
    val command: String? = null,
    val payload: String? = null,
)

internal object TransferProtocol {
    private val gson = Gson()

    fun encodeHeader(header: TransferHeader): ByteArray {
        return gson.toJson(header).toByteArray(Charsets.UTF_8)
    }

    fun decodeHeader(jsonBytes: ByteArray): TransferHeader {
        return gson.fromJson(jsonBytes.toString(Charsets.UTF_8), TransferHeader::class.java)
    }
}
