package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CyberArenaBackdrop
import com.example.data.GameMode
import com.example.data.GameUiState
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalSpotlight
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * شاشة الانضمام لغرفة بتصميم أفقي متجاوب للتابلت والهواتف مع رادار اكتشاف محلي.
 */
@Composable
fun JoinLobbyScreen(
    state: GameUiState,
    onRefreshDiscovery: () -> Unit,
    onJoinRoom: (String, Int) -> Unit,
    onToggleMyTeam: () -> Unit,
    onCaptureOutfit: () -> Unit = {},
    onLeave: () -> Unit
) {
    BackHandler { onLeave() }
    var manualIp by remember { mutableStateOf("192.168.") }

    val radarScale = if (state.isConnectedToHost || state.lowPowerMode) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "radar")
        val animatedRadar by inf.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "radarScale"
        )
        animatedRadar
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)
        val hPad = if (isTablet) 28.dp else 14.dp

        CyberArenaBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            SubScreenTopBar(
                title = if (state.isConnectedToHost) "صالة الانتظار" else "الانضمام لغرفة محلية",
                onBack = onLeave
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (isTablet) 12.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 22.dp else 14.dp)
            ) {
                if (state.isConnectedToHost) {
                    NeonGlassCard(
                        modifier = Modifier.weight(0.42f).fillMaxHeight(),
                        borderColor = CyberGreen
                    ) {
                        Column(
                            modifier = Modifier.padding(if (isTablet) 22.dp else 16.dp).fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TacticalSectionHeader(
                                    title = "متصل بالغرفة: ${state.roomCode}",
                                    accent = CyberGreen
                                )
                                Text(
                                    "المضيف: ${state.lanStatusBanner ?: state.hostIp}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    "${state.matchConfig.mode.labelAr} • صحة ${state.matchConfig.maxHp}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "بانتظار بدء المضيف للمعركة...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberAmber
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                Text(
                                    text = "تأكيد الإصابة: ${state.hitConfirmChannelAr}",
                                    fontSize = 10.sp,
                                    color = if (state.hasRearFlash) CyberGreen else CyberAmber,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("join_lobby_hit_confirm_channel"),
                                    textAlign = TextAlign.Center
                                )
                                if (state.matchConfig.mode.isTeamMode) {
                                    NeonActionButton(
                                        text = "تبديل فريقي",
                                        accentColor = NeonCyan,
                                        icon = Icons.Default.SwapHoriz,
                                        testTag = "client_toggle_team",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = onToggleMyTeam
                                    )
                                }
                            }
                        }
                    }
                    NeonGlassCard(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                        Column(modifier = Modifier.padding(if (isTablet) 20.dp else 14.dp).fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TacticalSectionHeader(
                                    title = "اللاعبون (${state.lanPlayers.size}/${state.matchConfig.maxPlayers})",
                                    accent = NeonCyan,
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
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.lanPlayers, key = { it.id }) { p ->
                                    LobbyPlayerRow(p, state.matchConfig.mode.isTeamMode, false) {}
                                }
                            }
                        }
                    }
                } else {
                    // اليمين: الرادار وقائمة الغرف المكتشفة
                    Column(
                        modifier = Modifier.weight(0.58f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(if (isTablet) 14.dp else 10.dp)
                    ) {
                        NeonGlassCard(borderColor = CyberGreen.copy(alpha = 0.68f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(if (isTablet) 16.dp else 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isTablet) 48.dp else 40.dp)
                                        .scale(radarScale)
                                        .background(CyberGreen.copy(alpha = 0.18f), CircleShape)
                                        .border(1.5.dp, CyberGreen, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Radar, null, tint = CyberGreen, modifier = Modifier.size(if (isTablet) 26.dp else 22.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "البحث التلقائي عن الغرف المحلية",
                                        style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TextPrimary
                                    )
                                    val statusMsg = state.connectionStatusMessage
                                    val isErrorStatus = statusMsg != null && (statusMsg.contains("تعذر") || statusMsg.contains("ممتلئة") || statusMsg.contains("انقطع") || statusMsg.contains("أدخل"))
                                    val isConnectingStatus = statusMsg != null && statusMsg.contains("جاري الاتصال")
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isConnectingStatus) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 2.dp,
                                                color = CyberAmber
                                            )
                                        }
                                        Text(
                                            statusMsg ?: "تأكد من الاتصال بنفس الواي فاي أو نقطة الاتصال",
                                            fontSize = if (isTablet) 12.sp else 11.sp,
                                            fontWeight = if (isErrorStatus || isConnectingStatus) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                isErrorStatus -> SignalRed
                                                isConnectingStatus -> CyberAmber
                                                else -> TextSecondary
                                            },
                                            maxLines = 2
                                        )
                                    }
                                }
                                NeonActionButton(
                                    text = "تحديث",
                                    accentColor = CyberGreen,
                                    icon = Icons.Default.Refresh,
                                    testTag = "refresh_rooms_button",
                                    onClick = onRefreshDiscovery
                                )
                            }
                        }

                        if (state.discoveredRooms.isEmpty()) {
                            NeonGlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    TacticalSpotlight(accentColor = CyberGreen, modifier = Modifier.fillMaxSize())
                                    Column(
                                        modifier = Modifier.padding(if (isTablet) 28.dp else 18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Radar,
                                            null,
                                            tint = CyberGreen.copy(alpha = 0.65f),
                                            modifier = Modifier.size(if (isTablet) 52.dp else 40.dp)
                                        )
                                        Text(
                                            "لا توجد غرف مكتشفة حالياً",
                                            style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            "اطلب من المضيف إنشاء غرفة محلية أو استخدم الاتصال المباشر بجانب الشاشة.",
                                            fontSize = if (isTablet) 13.sp else 12.sp,
                                            color = TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(state.discoveredRooms, key = { it.hostIp }) { room ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = SurfaceElevated.copy(alpha = 0.92f),
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.68f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(if (isTablet) 16.dp else 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    room.hostName,
                                                    style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = TextPrimary
                                                )
                                                Text(
                                                    "${room.mode.labelAr} • ${room.playerCount}/${room.maxPlayers} • كود ${room.roomCode}",
                                                    fontSize = 12.sp,
                                                    color = NeonCyan
                                                )
                                                Text(room.hostIp, fontFamily = ChakraPetchFontFamily, fontSize = 11.sp, color = TextSecondary)
                                            }
                                            NeonActionButton(
                                                text = "دخول",
                                                accentColor = CyberGreen,
                                                icon = Icons.Default.Login,
                                                testTag = "join_room_${room.roomCode}",
                                                onClick = { onJoinRoom(room.hostIp, room.port) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // اليسار: الاتصال المباشر عبر عنوان الشبكة
                    NeonGlassCard(
                        modifier = Modifier.weight(0.42f).fillMaxHeight(),
                        borderColor = CyberAmber.copy(alpha = 0.65f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(if (isTablet) 22.dp else 16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TacticalSectionHeader(
                                    title = "الاتصال المباشر بعنوان الشبكة",
                                    accent = CyberAmber
                                )
                                Text(
                                    "مفيد عند استخدام نقطة اتصال الهاتف (هوتسبوت) أو عند اللعب في غرف منزلية منفصلة.",
                                    fontSize = if (isTablet) 13.sp else 12.sp,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = manualIp,
                                    onValueChange = { manualIp = it },
                                    singleLine = true,
                                    placeholder = { Text("192.168.43.1", color = TextSecondary) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CyberAmber,
                                        unfocusedBorderColor = SurfaceBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("manual_ip_input")
                                )
                            }
                            NeonActionButton(
                                text = "اتصال الآن",
                                accentColor = CyberAmber,
                                testTag = "manual_connect_button",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onJoinRoom(manualIp, 45455) }
                            )
                        }
                    }
                }
            }
        }
    }
}
