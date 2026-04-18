package com.mysmartconnect.app.model

data class RemoteCommand(
    val type: String,
    val payload: String? = null,
)
