package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CyberArenaBackdrop
import com.example.data.GameMode
import com.example.data.GameUiState
import com.example.data.MatchConfig
import com.example.data.PlayerState
import com.example.tracking.HybridTrackingEngine
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

/**
 * شاشة غرفة المضيف بتصميم أفقي متجاوب للتابلت والهواتف مع اختيار نقاط الصحة (250 / 500 / 750).
 */
@Composable
fun HostLobbyScreen(
    state: GameUiState,
    onUpdateConfig: ((MatchConfig) -> MatchConfig) -> Unit,
    onToggleTeam: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onCaptureOutfit: () -> Unit = {},
    onStartMatch: () -> Unit,
    onLeave: () -> Unit
) {
    BackHandler { onLeave() }
    val cfg = state.matchConfig

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)
        val hPad = if (isTablet) 28.dp else 14.dp

        CyberArenaBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            SubScreenTopBar(title = "غرفة المضيف المحلية", onBack = onLeave)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (isTablet) 12.dp else 4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 22.dp else 12.dp)
            ) {
                // العمود الأول: بيانات السيرفر المحلي + إعدادات الجولة
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (isTablet) 14.dp else 8.dp)
                ) {
                    NeonGlassCard(borderColor = CyberGreen) {
                        Column(
                            modifier = Modifier.padding(if (isTablet) 18.dp else 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isTablet) 46.dp else 38.dp)
                                        .background(CyberGreen.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.WifiTethering,
                                        null,
                                        tint = CyberGreen,
                                        modifier = Modifier.size(if (isTablet) 26.dp else 22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "السيرفر المحلي جاهز على جهازك",
                                        style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CyberGreen
                                    )
                                    Text(
                                        "شارك الكود أو عنوان الشبكة مع أصدقائك على نفس الواي فاي",
                                        fontSize = if (isTablet) 12.sp else 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                HostCopyChip("كود الغرفة", state.roomCode, CyberAmber, isTablet, Modifier.weight(1f)) {
                                    onCopy("كود الغرفة", state.roomCode)
                                }
                                HostCopyChip("عنوان الشبكة", state.hostIp, NeonCyan, isTablet, Modifier.weight(1.35f)) {
                                    onCopy("عنوان الشبكة", state.hostIp)
                                }
                            }
                        }
                    }

                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = NeonCyan.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isTablet) 18.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isTablet) 12.dp else 8.dp)
                        ) {
                            TacticalSectionHeader(
                                title = "إعدادات الجولة",
                                accent = NeonCyan
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                SelectPill(
                                    text = "2 ضد 2",
                                    selected = cfg.mode == GameMode.TEAMS_2V2,
                                    accent = CyberGreen,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mode_teams_2v2",
                                    onClick = { onUpdateConfig { it.copy(mode = GameMode.TEAMS_2V2, friendlyFire = false) } }
                                )
                                SelectPill(
                                    text = "فرق 3 ضد 3",
                                    selected = cfg.mode == GameMode.TEAMS,
                                    accent = NeonCyan,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mode_teams",
                                    onClick = { onUpdateConfig { it.copy(mode = GameMode.TEAMS, friendlyFire = false) } }
                                )
                                SelectPill(
                                    text = "حر (8)",
                                    selected = cfg.mode == GameMode.FREE_FOR_ALL,
                                    accent = CyberAmber,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mode_ffa",
                                    onClick = { onUpdateConfig { it.copy(mode = GameMode.FREE_FOR_ALL, friendlyFire = false) } }
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "المدة:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                    modifier = Modifier.width(46.dp)
                                )
                                listOf(60 to "دقيقة", 120 to "دقيقتان", 180 to "3 دقائق", 300 to "5 دقائق").forEach { (sec, lbl) ->
                                    SelectPill(
                                        text = lbl,
                                        selected = cfg.durationSec == sec,
                                        accent = NeonMagenta,
                                        modifier = Modifier.weight(1f),
                                        testTag = "dur_$sec",
                                        onClick = { onUpdateConfig { it.copy(durationSec = sec) } }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "الصحة:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                    modifier = Modifier.width(46.dp)
                                )
                                listOf(250 to "250", 500 to "500 قياسي", 750 to "750").forEach { (hpVal, lbl) ->
                                    SelectPill(
                                        text = lbl,
                                        selected = cfg.maxHp == hpVal,
                                        accent = CyberGreen,
                                        modifier = Modifier.weight(1f),
                                        testTag = "hp_$hpVal",
                                        onClick = { onUpdateConfig { it.copy(maxHp = hpVal) } }
                                    )
                                }
                            }
                        }
                    }
                }

                // العمود الثاني: قائمة اللاعبين + زر البدء
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    NeonGlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .padding(if (isTablet) 18.dp else 14.dp)
                                .fillMaxSize()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TacticalSectionHeader(
                                    title = "اللاعبون المتصلون (${state.lanPlayers.size}/${cfg.maxPlayers})",
                                    accent = NeonMagenta,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = CyberAmber.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, CyberAmber.copy(alpha = 0.65f)),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("tracking_mode_badge")
                                ) {
                                    Text(
                                        text = state.trackingModeBadgeAr,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyberAmber,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val hasCapturedSignature = state.localLanPlayer?.outfitSigCompact?.isNotBlank() == true || state.outfitCaptured
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onCaptureOutfit)
                                    .testTag("pulse_test_button"),
                                color = if (hasCapturedSignature) CyberGreen.copy(alpha = 0.24f) else SurfaceElevated.copy(alpha = 0.90f),
                                border = BorderStroke(1.2.dp, if (hasCapturedSignature) CyberGreen else CyberAmber.copy(alpha = 0.72f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (hasCapturedSignature) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                                        contentDescription = "تصوير الوجه والملابس للتعرّف",
                                        tint = if (hasCapturedSignature) CyberGreen else CyberAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (hasCapturedSignature) "تم تصوير الوجه والملابس ✓ (إعادة التصوير)" else "تصوير الوجه والملابس للتعرّف",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasCapturedSignature) CyberGreen else CyberAmber
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "تأكيد الإصابة: ${state.hitConfirmChannelAr}",
                                fontSize = 10.sp,
                                color = TextSecondary,
                                modifier = Modifier.testTag("lobby_hit_confirm_channel")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.lanPlayers, key = { it.id }) { p ->
                                    LobbyPlayerRow(
                                        player = p,
                                        isTeamsMode = cfg.mode.isTeamMode,
                                        canSwapTeam = cfg.mode.isTeamMode,
                                        onToggleTeam = { onToggleTeam(p.id) }
                                    )
                                }
                            }
                            if (state.lanPlayers.size < 2) {
                                Text(
                                    "بانتظار انضمام لاعب واحد على الأقل من جهاز آخر...",
                                    fontSize = if (isTablet) 12.sp else 11.sp,
                                    color = CyberAmber
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    NeonActionButton(
                        text = "ابدأ المعركة",
                        accentColor = NeonMagenta,
                        icon = Icons.Default.PlayArrow,
                        enabled = state.lanPlayers.size >= 2,
                        testTag = "start_lan_match_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onStartMatch
                    )
                }
            }
        }
    }
}

@Composable
private fun HostCopyChip(
    label: String,
    value: String,
    accent: Color,
    isTablet: Boolean,
    modifier: Modifier = Modifier,
    onCopy: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onCopy),
        color = SurfaceElevated,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (isTablet) 14.dp else 10.dp, vertical = if (isTablet) 11.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(label, fontSize = if (isTablet) 11.sp else 10.sp, color = TextSecondary)
                Text(
                    value,
                    fontFamily = ChakraPetchFontFamily,
                    fontSize = if (isTablet) 20.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Icon(Icons.Default.ContentCopy, contentDescription = "نسخ", tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun SelectPill(
    text: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val pillShape = ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp)
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(pillShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) accent else SurfaceElevated,
        border = BorderStroke(1.5.dp, com.example.ui.theme.StudioInk),
        shape = pillShape
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = if (selected) com.example.ui.theme.BroadcastWhite else TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun LobbyPlayerRow(
    player: PlayerState,
    isTeamsMode: Boolean,
    canSwapTeam: Boolean,
    onToggleTeam: () -> Unit
) {
    val slotNum = if (player.slotNumber > 0) player.slotNumber else player.rank
    val badgeColor = if (isTeamsMode) player.team.color else Color(HybridTrackingEngine.slotColorHex(slotNum))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated.copy(alpha = 0.85f))
            .border(1.dp, badgeColor.copy(alpha = 0.58f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(badgeColor.copy(alpha = 0.22f), CircleShape)
                .border(1.2.dp, badgeColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "#$slotNum",
                fontFamily = ChakraPetchFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (player.isHost) "${player.name} (المضيف)" else player.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1
            )
            if (isTeamsMode) {
                Text("فريق ${player.team.labelAr}", fontSize = 11.sp, color = badgeColor)
            }
        }
        val parsedSig = com.example.tracking.OutfitSignature.fromCompactString(player.outfitSigCompact)
        val hasIdentity = player.outfitSigCompact.isNotBlank()
        Surface(
            color = if (hasIdentity) CyberGreen.copy(alpha = 0.16f) else CyberAmber.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, if (hasIdentity) CyberGreen.copy(alpha = 0.75f) else CyberAmber.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .padding(end = 4.dp)
                .testTag("player_identity_badge_${player.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (parsedSig != null) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(Color(HybridTrackingEngine.dominantPreviewColorArgb(parsedSig)), CircleShape)
                            .border(0.8.dp, Color.White, CircleShape)
                    )
                }
                Text(
                    text = if (hasIdentity) "بصمة ✓" else "بانتظار التصوير",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (hasIdentity) CyberGreen else CyberAmber,
                    maxLines = 1
                )
            }
        }
        if (canSwapTeam) {
            IconButton(onClick = onToggleTeam) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "تبديل الفريق", tint = badgeColor)
            }
        }
    }
}
