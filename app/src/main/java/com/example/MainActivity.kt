package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.DocumentViewModel
import com.example.ui.Screen
import com.example.ui.screens.*
import com.example.ui.theme.ArcMateCaptureTheme

class MainActivity : ComponentActivity() {

    private val viewModel: DocumentViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // SECURE SECURITY REQS: Prevent screenshot & recording throughout the whole application lifecycle
        // Note: Commented out for the AI Studio preview streaming to avoid a black screen in the browser emulator.
        // Uncomment the lines below when building the final production APK.
        /*
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        */

        enableEdgeToEdge()

        setContent {
            ArcMateCaptureTheme {
                val currentScreen by viewModel.currentScreen.collectAsState()

                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Crossfade(
                        targetState = currentScreen,
                        label = "screen_transition"
                    ) { screen ->
                        when (screen) {
                            is Screen.Login -> LoginScreen(viewModel = viewModel)
                            is Screen.Dashboard -> DashboardScreen(viewModel = viewModel)
                            is Screen.SystemGuideView -> SystemGuideScreen(viewModel = viewModel)
                            is Screen.GroupDocuments -> DocumentListScreen(viewModel = viewModel, groupId = screen.groupId)
                            is Screen.DocumentDetails -> DocumentDetailScreen(viewModel = viewModel, docId = screen.docId)
                            is Screen.AdminPanel -> AdminPanelScreen(viewModel = viewModel)
                            is Screen.AccessLogs -> AccessLogsScreen(viewModel = viewModel)
                            is Screen.Notifications -> NotificationsScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
