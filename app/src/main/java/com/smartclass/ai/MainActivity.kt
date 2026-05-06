package com.smartclass.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.navigation.NavGraph
import com.smartclass.ai.navigation.Screen
import com.smartclass.ai.ui.theme.SmartClassAITheme
import com.smartclass.ai.util.LanguagePreferenceStore
import com.smartclass.ai.util.LocaleHelper

class MainActivity : ComponentActivity() {

    // Apply saved locale BEFORE the layout is inflated
    override fun attachBaseContext(newBase: android.content.Context) {
        val langCode = LanguagePreferenceStore.getLanguageSync(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, langCode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SmartClassAITheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // ── POST_NOTIFICATIONS permission (Android 13+) ──────────────
                    // IMPORTANT: the launcher and LaunchedEffect must live INSIDE
                    // setContent so the Activity window is fully attached when the
                    // system dialog appears. Calling launch() from onCreate() before
                    // setContent() causes the dialog to be silently dropped on many
                    // Android versions because the window isn't visible yet.
                    val notificationPermLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { /* result no-op — FCM token already registered in SmartClassApp */ }

                    LaunchedEffect(Unit) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val perm = Manifest.permission.POST_NOTIFICATIONS
                            if (ContextCompat.checkSelfPermission(this@MainActivity, perm)
                                != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermLauncher.launch(perm)
                            }
                        }
                    }

                    val navController = rememberNavController()

                    val startDestination = when {
                        !LanguagePreferenceStore.isLanguageSelected(this) -> Screen.LanguageSelection.route
                        FirebaseAuth.getInstance().currentUser != null     -> Screen.Home.route
                        else                                               -> Screen.Login.route
                    }

                    val activity = this@MainActivity
                    NavGraph(
                        navController     = navController,
                        startDestination  = startDestination,
                        onLanguageChanged = { activity.recreate() }
                    )
                }
            }
        }
    }
}
