package com.example

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GameScreen
import com.example.ui.components.ChamferedRectShape
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CratesScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.GunsmithScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HostLobbyScreen
import com.example.ui.screens.JoinLobbyScreen
import com.example.ui.screens.LanBattleScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LoadoutScreen
import com.example.ui.screens.MatchResultScreen
import com.example.ui.screens.SeasonPassScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoloBattleScreen
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.LightWarsTheme
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioSurface
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            window.attributes = lp
        }
        enableImmersiveGamingMode()
        // Keep system bars hidden if OS attempts to reveal them during rotation/resume
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            val barsVisible = insets.isVisible(WindowInsetsCompat.Type.statusBars()) ||
                insets.isVisible(WindowInsetsCompat.Type.navigationBars())
            if (barsVisible) {
                view.post { enableImmersiveGamingMode() }
            }
            ViewCompat.onApplyWindowInsets(view, insets)
        }
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LightWarsTheme(darkTheme = state.darkModeEnabled) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!state.hasCompletedAuthChoice && !state.isGoogleSignedIn) {
                            AuthScreen(
                                state = state,
                                onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                onContinueAsGuest = { name -> viewModel.continueAsGuest(name) }
                            )
                        } else {
                            when (state.screen) {
                                GameScreen.HOME -> HomeScreen(
                                    state = state,
                                    onPlaySolo = { viewModel.startSoloMatch() },
                                    onHostRoom = { viewModel.hostLocalRoom() },
                                    onJoinRoom = { viewModel.navigateTo(GameScreen.JOIN_LOBBY) },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                    onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                    onNavigate = { viewModel.navigateTo(it) }
                                )
                                GameScreen.SOLO_BATTLE -> SoloBattleScreen(
                                    state = state,
                                    onFire = { viewModel.fireSoloWeapon() },
                                    onReload = { viewModel.reloadWeapon() },
                                    onDragLook = { dx, dy -> viewModel.adjustCameraLookByDrag(dx, dy) },
                                    onUsePowerUp = { viewModel.usePowerUp(it) },
                                    onRecenter = { viewModel.recenterRoomView() },
                                    onCollectDrop = { viewModel.collectRoomDrop(it) },
                                    onSelectBossCorePerk = { viewModel.selectBossCorePerk(it) },
                                    onExit = { viewModel.navigateHome() }
                                )
                                GameScreen.HOST_LOBBY -> HostLobbyScreen(
                                    state = state,
                                    onUpdateConfig = { viewModel.updateMatchConfig(it) },
                                    onToggleTeam = { viewModel.togglePlayerTeam(it) },
                                    onCopy = { lbl, txt -> viewModel.copyToClipboard(lbl, txt) },
                                    onCaptureOutfit = { viewModel.triggerIdentityPulseTest() },
                                    onStartMatch = { viewModel.startLanMatchFromHost() },
                                    onLeave = { viewModel.navigateHome() }
                                )
                                GameScreen.JOIN_LOBBY -> JoinLobbyScreen(
                                    state = state,
                                    onRefreshDiscovery = { viewModel.startSearchingRooms() },
                                    onJoinRoom = { ip, port -> viewModel.joinRoom(ip, port) },
                                    onToggleMyTeam = { viewModel.togglePlayerTeam(state.playerId) },
                                    onCaptureOutfit = { viewModel.triggerIdentityPulseTest() },
                                    onLeave = { viewModel.navigateHome() }
                                )
                                GameScreen.LAN_BATTLE -> LanBattleScreen(
                                    state = state,
                                    onFire = { viewModel.fireLanWeapon() },
                                    onReload = { viewModel.reloadWeapon() },
                                    onDragLook = { dx, dy -> viewModel.adjustCameraLookByDrag(dx, dy) },
                                    onUsePowerUp = { viewModel.usePowerUp(it) },
                                    onColorTeamDetected = { viewModel.updateCameraDetectedTeam(it) },
                                    onPersonSightUpdated = { viewModel.updatePersonSight(it) },
                                    onExit = { viewModel.navigateHome() }
                                )
                                GameScreen.MATCH_RESULT -> {
                                    val res = state.lastMatchResult
                                    if (res != null) {
                                        MatchResultScreen(
                                            result = res,
                                            onRematch = { viewModel.startSoloMatch() },
                                            onBackToLobby = { viewModel.returnToLobbyAfterMatch() },
                                            onGoHome = { viewModel.navigateHome() }
                                        )
                                    } else {
                                        HomeScreen(
                                            state = state,
                                            onPlaySolo = { viewModel.startSoloMatch() },
                                            onHostRoom = { viewModel.hostLocalRoom() },
                                            onJoinRoom = { viewModel.navigateTo(GameScreen.JOIN_LOBBY) },
                                            onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                            onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                            onNavigate = { viewModel.navigateTo(it) }
                                        )
                                    }
                                }
                                GameScreen.LOADOUT -> LoadoutScreen(
                                    state = state,
                                    onSelectBlaster = { viewModel.selectBlaster(it) },
                                    onToggleFlashBang = { viewModel.toggleEquipFlashBang(it) },
                                    onToggleCooldown = { viewModel.toggleEquipCooldown(it) },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                                GameScreen.GUNSMITH -> GunsmithScreen(
                                    state = state,
                                    onEquipItem = { slot, itemId -> viewModel.equipGunsmithItem(slot, itemId) },
                                    onResetFactory = { viewModel.resetGunsmithToFactory() },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateTo(GameScreen.LOADOUT) }
                                )
                                GameScreen.SEASON_PASS -> SeasonPassScreen(
                                    state = state,
                                    onClaimTier = { viewModel.claimSeasonTier(it) },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                                GameScreen.LOOT_BOXES -> CratesScreen(
                                    state = state,
                                    onClaimDaily = { viewModel.claimDailyLoginBox() },
                                    onOpenBox = { viewModel.openLootBox(it) },
                                    onDismissReward = { viewModel.dismissLootReward() },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                                GameScreen.LEADERBOARD -> LeaderboardScreen(
                                    state = state,
                                    onRefresh = { viewModel.refreshGlobalLeaderboard() },
                                    onAddFriend = { viewModel.addFriendFromLeaderboard(it) },
                                    onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                                GameScreen.FRIENDS -> FriendsScreen(
                                    state = state,
                                    onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                    onCopyCode = { code -> viewModel.copyToClipboard("كود الصديق", code) },
                                    onAddFriendByCode = { code -> viewModel.addFriendByCode(code) },
                                    onRemoveFriend = { uid -> viewModel.removeFriend(uid) },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                                GameScreen.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onSaveName = { viewModel.updatePlayerName(it) },
                                    onToggleSound = { viewModel.toggleSound(it) },
                                    onToggleHaptics = { viewModel.toggleHaptics(it) },
                                    onToggleCamera = { viewModel.toggleCamera(it) },
                                    onToggleGyro = { viewModel.toggleGyro(it) },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                    onToggleLowPowerMode = { viewModel.toggleLowPowerMode(it) },
                                    onGoogleSignIn = { viewModel.signInWithGoogle(this@MainActivity) },
                                    onGoogleSignOut = { viewModel.signOutGoogle(this@MainActivity) },
                                    onResetStats = { viewModel.resetStats() },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onBack = { viewModel.navigateHome() }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = state.toastMessage != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
                        ) {
                            val toastShape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp)
                            Box(
                                modifier = Modifier
                                    .background(HudInk, toastShape)
                                    .border(1.5.dp, BroadcastRed, toastShape)
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = state.toastMessage.orEmpty(),
                                    color = BroadcastWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveGamingMode()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableImmersiveGamingMode()
    }

    private fun enableImmersiveGamingMode() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
