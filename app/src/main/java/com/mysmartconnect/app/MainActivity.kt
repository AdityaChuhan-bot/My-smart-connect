package com.mysmartconnect.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.mysmartconnect.app.ui.MainViewModel
import com.mysmartconnect.app.ui.SmartConnectApp
import com.mysmartconnect.app.ui.theme.MySmartConnectTheme

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()
    private var permissionsGranted by mutableStateOf(false)

    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        permissionsGranted = results.values.all { it }
        if (permissionsGranted) {
            viewModel.selectScreen(viewModel.uiState.value.currentScreen)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestRuntimePermissions()

        setContent {
            MySmartConnectTheme {
                SmartConnectApp(
                    viewModel = viewModel,
                    permissionsGranted = permissionsGranted,
                    onRequestPermissions = { requestRuntimePermissions() }
                )
            }
        }
    }

    private fun requestRuntimePermissions() {
        val permissionList = mutableListOf<String>().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            add(Manifest.permission.CAMERA)
        }
        requestPermissions.launch(permissionList.toTypedArray())
    }
}
