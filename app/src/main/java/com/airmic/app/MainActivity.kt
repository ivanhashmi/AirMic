package com.airmic.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airmic.app.ui.AirMicScreen
import com.airmic.app.ui.AirMicViewModel
import com.airmic.app.ui.theme.AirMicTheme
import com.airmic.app.util.PermissionHelper

class MainActivity : ComponentActivity() {

    private val viewModel: AirMicViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        // Request required permissions on first launch if microphone isn't granted yet
        if (!PermissionHelper.hasRecordAudio(this) || !PermissionHelper.hasBluetoothConnect(this)) {
            permissionLauncher.launch(PermissionHelper.requiredPermissions())
        }

        setContent {
            AirMicTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                AirMicScreen(
                    state = state,
                    onRequestPermissions = {
                        permissionLauncher.launch(PermissionHelper.requiredPermissions())
                    },
                    onSetLive = viewModel::setLive,
                    onToggleLive = viewModel::toggleLive,
                    onModeChange = viewModel::setMicMode,
                    onGainChange = viewModel::setGainDb,
                    onNoiseGateChange = viewModel::setNoiseGatePercent,
                    onPlayChime = viewModel::playChime,
                    onKeepAliveChange = viewModel::setKeepAliveInBackground
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }
}
