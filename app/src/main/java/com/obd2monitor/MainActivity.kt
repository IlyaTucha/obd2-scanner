package com.obd2monitor

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.obd2monitor.data.preferences.UserPreferences
import com.obd2monitor.domain.model.InterfaceStyle
import com.obd2monitor.service.AutoSessionManager
import com.obd2monitor.ui.navigation.AppNavigation
import com.obd2monitor.ui.theme.OBD2Theme
import com.obd2monitor.ui.theme.LocalInterfaceStyle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var sessions: AutoSessionManager
    @Inject lateinit var preferences: UserPreferences

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* пользователь ответил — работаем с тем, что дали */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        var interfaceReady = false
        splash.setKeepOnScreenCondition { !interfaceReady }
        requestRuntimePermissions()
        setContent {
            val style by preferences.interfaceStyle.collectAsStateWithLifecycle<InterfaceStyle?>(initialValue = null)
            val savedStyle = style ?: return@setContent
            CompositionLocalProvider(LocalInterfaceStyle provides savedStyle) {
                OBD2Theme { AppNavigation() }
            }
            SideEffect { interfaceReady = true }
        }
        lifecycleScope.launch {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            sessions.onPhoneOpened()
        }
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms += Manifest.permission.BLUETOOTH_CONNECT
            perms += Manifest.permission.BLUETOOTH_SCAN
        }
        perms += Manifest.permission.ACCESS_COARSE_LOCATION
        perms += Manifest.permission.ACCESS_FINE_LOCATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
