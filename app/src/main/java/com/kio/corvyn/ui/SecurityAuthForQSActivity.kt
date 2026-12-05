package com.kio.corvyn.ui

import android.os.Bundle
import android.view.WindowManager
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

/**
 * Transient authentication gate for Quick Settings tile & G-Motion gesture unhide.
 * Verifies password/biometrics cleanly without leaving the main vault permanently
 * unlocked if the user later opens Corvyn normally.
 */
class SecurityAuthForQSActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CorvynApplication
        if (app.prefs.current.blockScreenshots || app.prefs.current.hideFromRecents) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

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
                        onVerifyPassword = { pw -> app.prefs.verifyPassword(pw) },
                        onRequestBiometric = {
                            SecurityManager.promptBiometric(
                                activity = this@SecurityAuthForQSActivity,
                                title = "Unhide Corvyn",
                                subtitle = "Verify to unhide from Quick Settings",
                                onSuccess = {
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
