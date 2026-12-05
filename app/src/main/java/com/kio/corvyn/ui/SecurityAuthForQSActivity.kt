package com.kio.corvyn.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.ui.screens.LockScreen
import com.kio.corvyn.ui.theme.CorvynTheme

class SecurityAuthForQSActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CorvynApplication

        setContent {
            val state by app.prefs.state.collectAsState()
            CorvynTheme(
                themeMode = state.themeMode,
                dynamicColor = state.enableDynamicColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LockScreen(
                        biometricEnabled = state.enableBiometricAuth &&
                            SecurityManager.isBiometricAvailable(this@SecurityAuthForQSActivity),
                        onVerifyPassword = { pw -> app.securityManager.unlockWithPassword(pw) },
                        onRequestBiometric = {
                            SecurityManager.promptBiometric(
                                activity = this@SecurityAuthForQSActivity,
                                title = "Unhide Corvyn",
                                subtitle = "Verify to unhide from Quick Settings",
                                onSuccess = {
                                    app.securityManager.markUnlockedBiometric()
                                    app.hiderEngine.unhideAsync()
                                    finish()
                                },
                                onError = {}
                            )
                        },
                        onUnlocked = {
                            app.hiderEngine.unhideAsync()
                            finish()
                        }
                    )
                }
            }
        }
    }
}
