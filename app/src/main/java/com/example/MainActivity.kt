package com.example

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.GameScreen
import com.example.data.model.InGameModal
import com.example.engine.render.HekayatGLRenderer
import com.example.ui.screens.CharacterCustomizeScreen
import com.example.ui.screens.GameplayHud
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.InGameModalOverlay
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.NameInputScreen
import com.example.ui.screens.PauseScreen
import com.example.ui.screens.PortraitGuardOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.screens.WorldMapScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    private var glView: GLSurfaceView? = null
    private lateinit var renderer: HekayatGLRenderer

    override fun onCreate(savedInstanceState: Bundle?) {
        // Strictly enforce landscape orientation programmatically in addition to Manifest!
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setBackgroundDrawable(ColorDrawable(0xFF161F2C.toInt()))

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        renderer = HekayatGLRenderer(applicationContext) { dt, fps ->
            viewModel.markGlReady()
            viewModel.stepSimulation(dt, fps)
            renderer.stateSnapshot = viewModel.liveState
        }

        setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    var isPortraitGuard by remember { mutableStateOf(false) }

                    LaunchedEffect(state) {
                        renderer.stateSnapshot = viewModel.liveState
                    }

                    // Attach GLSurfaceView immediately in pass 1 (no BoxWithConstraints subcomposition delay!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { size ->
                                if (size.width > 0 && size.height > 0) {
                                    isPortraitGuard = size.width < size.height
                                }
                            }
                    ) {
                        // Live 3D OpenGL ES Egyptian City Viewport running beneath all UI!
                        AndroidView(
                            factory = { ctx ->
                                GLSurfaceView(ctx).apply {
                                    holder.setFormat(PixelFormat.OPAQUE)
                                    setEGLContextClientVersion(2)
                                    setEGLConfigChooser(8, 8, 8, 0, 16, 0)
                                    preserveEGLContextOnPause = true
                                    setRenderer(renderer)
                                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                    glView = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isPortraitGuard) {
                            PortraitGuardOverlay()
                        } else {
                            GameUiOverlayHost(
                                viewModel = viewModel,
                                state = state
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        viewModel.startAudioDelayed(500L)
    }

    override fun onPause() {
        viewModel.cancelAudioStart()
        viewModel.saveProgress(false)
        viewModel.audioEngine.stop()
        glView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        renderer.cancelBackgroundWork()
        viewModel.cancelAudioStart()
        viewModel.audioEngine.stop()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun GameUiOverlayHost(
    viewModel: GameViewModel,
    state: com.example.data.model.GameUiState
) {
    // Handle Android Back button gracefully in every screen/modal
    BackHandler(enabled = state.screen != GameScreen.TITLE || state.activeModal != InGameModal.NONE) {
        when {
            state.activeModal != InGameModal.NONE -> viewModel.closeModal()
            state.screen == GameScreen.LOADING -> Unit
            state.screen == GameScreen.PLAYING -> viewModel.navigateTo(GameScreen.PAUSED)
            state.screen == GameScreen.PAUSED -> viewModel.navigateTo(GameScreen.PLAYING)
            else -> viewModel.navigateTo(GameScreen.TITLE)
        }
    }

    when (state.screen) {
        GameScreen.TITLE -> TitleScreen(
            playerName = if (state.player.appearance.hasEnteredName) state.player.appearance.name else "",
            hasSavedGame = state.hasSavedGame,
            isRamadan = state.calendar.currentEvent.isRamadan,
            onContinue = { viewModel.continueSavedGame() },
            onNewGame = { viewModel.startNewGame() },
            onCustomize = { viewModel.navigateTo(GameScreen.CHARACTER_CUSTOMIZE) },
            onOpenMap = { viewModel.navigateTo(GameScreen.WORLD_MAP) },
            onOpenSettings = { viewModel.navigateTo(GameScreen.SETTINGS) },
            onOpenHelp = { viewModel.navigateTo(GameScreen.HELP) }
        )
        GameScreen.NAME_INPUT -> NameInputScreen(
            initialName = if (state.player.appearance.hasEnteredName) state.player.appearance.name else "",
            showBack = state.player.appearance.hasEnteredName,
            onConfirmName = { viewModel.submitPlayerName(it) },
            onBack = { viewModel.navigateTo(GameScreen.TITLE) }
        )
        GameScreen.LOADING -> LoadingScreen(
            progress = state.loadingProgress,
            stageLabel = state.loadingStageLabel
        )
        GameScreen.PLAYING -> {
            GameplayHud(
                state = state,
                onMoveJoystick = { x, y ->
                    viewModel.moveInputX = x
                    viewModel.moveInputY = y
                },
                onDriveControls = { thr, str, hb ->
                    viewModel.driveThrottle = thr
                    viewModel.driveSteer = str
                    viewModel.driveHandbrake = hb
                },
                onRotateCamera = { dx, dy -> viewModel.rotateCamera(dx, dy) },
                onJump = { viewModel.jump() },
                onToggleSprint = { viewModel.toggleSprint() },
                onHorn = { viewModel.triggerHorn() },
                onEnterExitVehicle = { viewModel.enterOrExitVehicle() },
                onToggleVehicleDoor = { viewModel.toggleVehicleDoor() },
                onPerformFocusInteract = { viewModel.performFocusInteraction() },
                onEnterExitHome = { viewModel.enterOrExitHome() },
                onSleepAtHome = { viewModel.sleepAtHome() },
                onTalkNearby = { viewModel.openDialogueWithNearbyNpc() },
                onCycleCamera = { viewModel.cycleCameraMode() },
                onOpenModal = { viewModel.openModal(it) },
                onOpenMap = { viewModel.navigateTo(GameScreen.WORLD_MAP) },
                onPause = { viewModel.navigateTo(GameScreen.PAUSED) },
                onToggleMute = { viewModel.updateSettings { s -> s.copy(muted = !s.muted) } },
                onPayBail = { viewModel.payBailAndRelease() },
                onAcceptCall = { viewModel.acceptIncomingCall() },
                onDismissCall = { viewModel.dismissIncomingCall() }
            )
            InGameModalOverlay(
                state = state,
                onClose = { viewModel.closeModal() },
                onSendOption = { viewModel.sendDialogueOption(it) },
                onSendFreeText = { viewModel.sendDialogueText(it) },
                onTalkNpc = { viewModel.openDialogueWith(it) },
                onSendPhoneReply = { sid, sname, txt -> viewModel.sendPhoneReply(sid, sname, txt) },
                onBuyProperty = { viewModel.buyProperty(it) },
                onHireWorker = { viewModel.hireWorker(it) },
                onBuyFurniture = { viewModel.buyFurniture(it) },
                onBuyOrSpawnVehicle = { viewModel.buyOrSpawnVehicle(it) },
                onBuyOrEquipClothing = { viewModel.buyOrEquipClothing(it) },
                onStartJob = { viewModel.startJob(it) },
                onToggleRamadan = { viewModel.toggleRamadanPreview() },
                onSleepAtHome = { viewModel.sleepAtHome() },
                onAddChild = { viewModel.addChildMilestone(it) },
                onCommitCrime = { viewModel.commitCrime(it) },
                onPayBail = { viewModel.payBailAndRelease() }
            )
        }
        GameScreen.PAUSED -> PauseScreen(
            onResume = { viewModel.navigateTo(GameScreen.PLAYING) },
            onSave = { viewModel.saveProgress(true) },
            onMap = { viewModel.navigateTo(GameScreen.WORLD_MAP) },
            onCustomize = { viewModel.navigateTo(GameScreen.CHARACTER_CUSTOMIZE) },
            onSettings = { viewModel.navigateTo(GameScreen.SETTINGS) },
            onTitle = {
                viewModel.saveProgress(false)
                viewModel.navigateTo(GameScreen.TITLE)
            }
        )
        GameScreen.WORLD_MAP -> WorldMapScreen(
            state = state,
            onFastTravel = { x, z, label -> viewModel.fastTravel(x, z, label) },
            onBack = { viewModel.navigateTo(GameScreen.PLAYING) }
        )
        GameScreen.CHARACTER_CUSTOMIZE -> CharacterCustomizeScreen(
            current = state.player.appearance,
            onUpdate = { viewModel.updateAppearance(it) },
            onBack = { viewModel.navigateTo(GameScreen.TITLE) }
        )
        GameScreen.SETTINGS -> SettingsScreen(
            settings = state.settings,
            fpsEstimate = state.fpsEstimate,
            onUpdate = { viewModel.updateSettings(it) },
            onBack = { viewModel.navigateTo(GameScreen.TITLE) }
        )
        GameScreen.HELP -> HelpScreen(onBack = { viewModel.navigateTo(GameScreen.TITLE) })
    }
}
