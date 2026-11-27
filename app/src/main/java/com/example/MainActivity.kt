package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.SchoolGLView
import com.example.model.ScreenState
import com.example.ui.components.AboutDialog
import com.example.ui.components.HowToPlayDialog
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.GameplayHud
import com.example.ui.screens.InteractionInfoDialog
import com.example.ui.screens.LobbyAndCharacterScreen
import com.example.ui.screens.PauseMenuDialog
import com.example.ui.screens.StartScreen
import com.example.ui.theme.SchoolLifeTheme
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by gameViewModel.uiState.collectAsStateWithLifecycle()

            SchoolLifeTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent Live 3D OpenGL ES Campus Canvas
                    SchoolGLView(
                        renderer = gameViewModel.renderer,
                        allowTouchOrbit = state.screen == ScreenState.GAMEPLAY || state.screen == ScreenState.LOBBY,
                        modifier = Modifier.fillMaxSize()
                    )

                    when (state.screen) {
                        ScreenState.START_MENU -> {
                            StartScreen(
                                connectionStatus = state.connectionStatus,
                                onPlayClick = gameViewModel::navigateToLobby,
                                onHowToPlayClick = { gameViewModel.setShowHowToPlay(true) },
                                onSettingsClick = { gameViewModel.setShowSettings(true) },
                                onAboutClick = { gameViewModel.setShowAbout(true) }
                            )
                        }
                        ScreenState.LOBBY -> {
                            BackHandler { gameViewModel.returnToMainMenu() }
                            LobbyAndCharacterScreen(
                                state = state,
                                onBack = gameViewModel::returnToMainMenu,
                                onNameChange = gameViewModel::updatePlayerDisplayName,
                                onPreviewCharacter = gameViewModel::previewCharacter,
                                onPreviewAnimChange = gameViewModel::setPreviewAnim,
                                onHostLanRoom = gameViewModel::hostLanRoom,
                                onCreateRemoteRoom = gameViewModel::createRemoteRoom,
                                onJoinRoom = gameViewModel::joinRoom,
                                onToggleReady = gameViewModel::toggleReady,
                                onStartGame = gameViewModel::startMultiplayerGame,
                                onLeaveRoom = gameViewModel::leaveRoom,
                                onExploreSolo = gameViewModel::startSoloCampus,
                                onCopyCodeNotify = gameViewModel::showBanner
                            )
                        }
                        ScreenState.GAMEPLAY -> {
                            BackHandler {
                                when {
                                    state.showMapModal -> gameViewModel.toggleMapModal()
                                    state.showChatDrawer -> gameViewModel.toggleChatDrawer()
                                    state.showEmoteWheel -> gameViewModel.toggleEmoteWheel()
                                    state.interactionModal != null -> gameViewModel.dismissInteractionModal()
                                    else -> gameViewModel.togglePauseMenu()
                                }
                            }
                            GameplayHud(
                                state = state,
                                onJoystickMove = gameViewModel::setJoystickInput,
                                onToggleRun = gameViewModel::toggleRun,
                                onJump = gameViewModel::jump,
                                onInteract = gameViewModel::interactWithNearest,
                                onStandUp = gameViewModel::standUp,
                                onToggleEmotes = gameViewModel::toggleEmoteWheel,
                                onToggleChat = gameViewModel::toggleChatDrawer,
                                onToggleMap = gameViewModel::toggleMapModal,
                                onToggleFriends = gameViewModel::toggleFriendsDrawer,
                                onOpenSettings = { gameViewModel.setShowSettings(true) },
                                onTogglePause = gameViewModel::togglePauseMenu,
                                onSendChat = gameViewModel::sendChatMessage,
                                onToggleLocalChat = gameViewModel::toggleLocalChatMode,
                                onToggleMutePlayer = gameViewModel::toggleMutePlayer,
                                onSelectEmote = gameViewModel::triggerEmote,
                                onFastTravel = gameViewModel::fastTravelToZone,
                                onCricketSwing = gameViewModel::swingCricketBat,
                                onBasketballShoot = gameViewModel::shootBasketball,
                                onQuizAnswer = gameViewModel::submitQuizAnswer,
                                onStopMiniGame = gameViewModel::stopMiniGame
                            )
                        }
                    }

                    // Transient status / server notification banner
                    AnimatedVisibility(
                        visible = state.statusBanner != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 12.dp, start = 24.dp, end = 24.dp)
                    ) {
                        state.statusBanner?.let { banner ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xEE1E293B),
                                tonalElevation = 6.dp
                            ) {
                                Text(
                                    text = banner,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Global Modals
                    if (state.showHowToPlay) {
                        HowToPlayDialog(onDismiss = { gameViewModel.setShowHowToPlay(false) })
                    }
                    if (state.showAbout) {
                        AboutDialog(onDismiss = { gameViewModel.setShowAbout(false) })
                    }
                    if (state.showSettings) {
                        SettingsDialog(
                            settings = state.settings,
                            onSave = gameViewModel::updateSettings,
                            onDismiss = { gameViewModel.setShowSettings(false) }
                        )
                    }
                    if (state.showPauseMenu) {
                        PauseMenuDialog(
                            onResume = gameViewModel::togglePauseMenu,
                            onHowToPlay = {
                                gameViewModel.togglePauseMenu()
                                gameViewModel.setShowHowToPlay(true)
                            },
                            onSettings = {
                                gameViewModel.togglePauseMenu()
                                gameViewModel.setShowSettings(true)
                            },
                            onLeaveToLobby = gameViewModel::leaveRoom,
                            onMainMenu = gameViewModel::returnToMainMenu
                        )
                    }
                    state.interactionModal?.let { modal ->
                        InteractionInfoDialog(
                            data = modal,
                            onDismiss = gameViewModel::dismissInteractionModal
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameViewModel.onKeyChanged(keyCode, true)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameViewModel.onKeyChanged(keyCode, false)) return true
        return super.onKeyUp(keyCode, event)
    }
}
