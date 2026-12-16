package com.novahdmi.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.ShortcutAction
import com.novahdmi.app.ui.NovaHdmiViewModel
import com.novahdmi.app.ui.screens.FullScreenPlayerScreen
import com.novahdmi.app.ui.screens.HomeScreen
import com.novahdmi.app.ui.screens.LauncherIntegrationScreen
import com.novahdmi.app.ui.screens.SettingsAndCapabilitiesScreen
import com.novahdmi.app.ui.screens.SetupWizardScreen
import com.novahdmi.app.ui.screens.SourceEditorScreen
import com.novahdmi.app.ui.theme.NovaHdmiTheme

class MainActivity : ComponentActivity() {

    private val viewModel: NovaHdmiViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val navController = rememberNavController()
            var editingSource by remember { mutableStateOf<HdmiSource?>(null) }

            LaunchedEffect(intent) {
                viewModel.handleDeepLink(intent?.data) {
                    navController.navigate("wizard")
                }
            }

            NovaHdmiTheme(preferences = uiState.preferences) {
                val activePlayerSource = uiState.internal.activePlayerSourceId?.let { id ->
                    uiState.sources.firstOrNull { it.id == id }
                }

                if (activePlayerSource != null) {
                    FullScreenPlayerScreen(
                        source = activePlayerSource,
                        allSources = uiState.sources,
                        accentColorHex = uiState.preferences.accentColorHex,
                        onUpdateSource = { viewModel.upsertSource(it) },
                        onSwitchSourceInPlayer = { viewModel.openStreamPlayer(it) },
                        onSwitchPhysicalTv = { viewModel.switchPhysicalInput(it) },
                        onClose = { viewModel.closeStreamPlayer() }
                    )
                } else {
                    NavHost(
                        navController = navController,
                        startDestination = "home"
                    ) {
                        composable("home") {
                            HomeScreen(
                                uiState = uiState,
                                onSwitchPhysical = { src ->
                                    viewModel.switchPhysicalInput(src) { finish() }
                                },
                                onWatchInApp = { src -> viewModel.openStreamPlayer(src) },
                                onEditSource = { src ->
                                    editingSource = src
                                    navController.navigate("editor")
                                },
                                onAddSource = {
                                    editingSource = null
                                    navController.navigate("editor")
                                },
                                onToggleFavorite = { src -> viewModel.toggleFavorite(src.id) },
                                onOpenSetupWizard = { navController.navigate("wizard") },
                                onOpenLauncherSettings = { navController.navigate("launcher") },
                                onOpenSettings = { navController.navigate("settings") },
                                onDismissNotice = { viewModel.clearHudNotice() }
                            )
                        }

                        composable("editor") {
                            SourceEditorScreen(
                                initialSource = editingSource,
                                uiState = uiState,
                                onSave = { updated ->
                                    viewModel.upsertSource(updated)
                                    navController.popBackStack()
                                },
                                onDelete = { id ->
                                    viewModel.deleteSource(id)
                                    navController.popBackStack()
                                },
                                onLearnBroadLinkIr = { ctrl -> viewModel.learnBroadLinkIr(ctrl) },
                                onTestSwitch = { src -> viewModel.switchPhysicalInput(src) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("wizard") {
                            SetupWizardScreen(
                                uiState = uiState,
                                onScanNetwork = { viewModel.scanLocalNetwork() },
                                onProbeIp = { ip -> viewModel.probeManualIp(ip) },
                                onPairController = { ctrl, secret, cb ->
                                    viewModel.pairAndInspectController(ctrl, secret, cb)
                                },
                                onSubmitAndroidTvPin = { ctrl, pin ->
                                    viewModel.submitAndroidTvPin(ctrl, pin)
                                },
                                onSaveController = { ctrl, secret ->
                                    viewModel.upsertController(ctrl, secret)
                                },
                                onSaveSources = { list ->
                                    list.forEach { viewModel.upsertSource(it) }
                                },
                                onTestSwitch = { src -> viewModel.switchPhysicalInput(src) },
                                onFinish = {
                                    viewModel.updatePreferences { it.copy(onboardingCompleted = true) }
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable("launcher") {
                            LauncherIntegrationScreen(
                                uiState = uiState,
                                onToggleAlias = { alias, enabled ->
                                    viewModel.toggleLauncherAlias(alias, enabled)
                                },
                                onCycleSourceShortcutAction = { sourceId ->
                                    val src = uiState.sources.firstOrNull { it.id == sourceId } ?: return@LauncherIntegrationScreen
                                    val vals = ShortcutAction.entries
                                    val next = vals[(vals.indexOf(src.shortcutAction) + 1) % vals.size]
                                    viewModel.upsertSource(src.copy(shortcutAction = next))
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("settings") {
                            SettingsAndCapabilitiesScreen(
                                uiState = uiState,
                                onUpdatePreferences = { transform -> viewModel.updatePreferences(transform) },
                                onDeleteController = { id -> viewModel.deleteController(id) },
                                onRefreshCapabilities = { viewModel.refreshCapabilities() },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDeepLink(intent.data) {
            // Setup deep link handled on next recomposition if needed
        }
    }
}
