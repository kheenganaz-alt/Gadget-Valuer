package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.GadgetAiService
import com.example.data.GadgetCommunityRepository
import com.example.data.GadgetRepository
import com.example.data.ThemePreferences
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.auth.AuthScreen
import com.example.ui.components.postLocalAlertNotification
import com.example.ui.screens.MainAppShell
import com.example.ui.theme.GadgetValuerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check before Compose UI or ViewModels initialize.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val themePreferences = ThemePreferences(applicationContext)
        val repository = GadgetRepository(applicationContext)
        val communityRepository = GadgetCommunityRepository(repository.db)
        val aiService = GadgetAiService()

        setContent {
            val isDarkMode by themePreferences.isDarkMode.collectAsStateWithLifecycle(initialValue = false)
            val isAlertsEnabled by themePreferences.isAlertsEnabled.collectAsStateWithLifecycle(initialValue = false)
            val appScope = rememberCoroutineScope()

            GadgetValuerTheme(darkTheme = isDarkMode) {
                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose {
                        Firebase.auth.removeAuthStateListener(listener)
                    }
                }

                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(user.uid) {
                        val vm: MainViewModel = viewModel(
                            key = user.uid,
                            factory = MainViewModelFactory(
                                repository = repository,
                                communityRepository = communityRepository,
                                aiService = aiService,
                                currentUserId = user.uid
                            )
                        )

                        // Deliver real local Android notifications for newly arrived unread cloud alerts
                        val notifications by vm.notifications.collectAsStateWithLifecycle()
                        val seenIds = remember { mutableSetOf<String>() }
                        androidx.compose.runtime.LaunchedEffect(notifications, isAlertsEnabled) {
                            if (isAlertsEnabled) {
                                notifications.filter { !it.read && it.id.isNotBlank() && it.id !in seenIds }.forEach { n ->
                                    seenIds.add(n.id)
                                    postLocalAlertNotification(
                                        context = applicationContext,
                                        title = n.title,
                                        message = n.message,
                                        notificationId = n.id.hashCode()
                                    )
                                }
                            } else {
                                notifications.forEach { if (it.id.isNotBlank()) seenIds.add(it.id) }
                            }
                        }

                        androidx.compose.runtime.LaunchedEffect(vm, isAlertsEnabled) {
                            vm.targetHitEvents.collect { (gadgetName, midpoint) ->
                                if (isAlertsEnabled) {
                                    postLocalAlertNotification(
                                        context = applicationContext,
                                        title = "Target Price Hit: $gadgetName",
                                        message = "Estimated UK Used midpoint dropped to ${com.example.ui.components.formatNaira(midpoint)}.",
                                        notificationId = ("target_$gadgetName").hashCode()
                                    )
                                }
                            }
                        }

                        MainAppShell(
                            viewModel = vm,
                            isDarkMode = isDarkMode,
                            isAlertsEnabled = isAlertsEnabled,
                            onToggleDarkMode = { enabled ->
                                appScope.launch { themePreferences.setDarkMode(enabled) }
                            },
                            onToggleAlerts = { enabled ->
                                appScope.launch { themePreferences.setAlertsEnabled(enabled) }
                            }
                        )
                    }
                }
            }
        }
    }
}
