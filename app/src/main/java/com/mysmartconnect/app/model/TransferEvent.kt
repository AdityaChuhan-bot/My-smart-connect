package com.mysmartconnect.app.model

data class TransferEvent(
    val fileName: String,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedText: String,
    val message: String,
)
