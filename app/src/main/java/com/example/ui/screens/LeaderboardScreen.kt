package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.LeaderboardEntry
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.OfficialGoogleSignInButton
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalSpotlight
import com.example.ui.components.TacticalStatBadge
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioInk
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun LeaderboardScreen(
    state: GameUiState,
    onRefresh: () -> Unit = {},
    onAddFriend: (LeaderboardEntry) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var showGlobal by remember { mutableStateOf(true) }
    val activeEntries = if (showGlobal) state.globalLeaderboard else state.leaderboard
    val friendIds = remember(state.friends) { state.friends.map { it.friendUid }.toSet() }
    val myGlobalRank = remember(state.globalLeaderboard) {
        state.globalLeaderboard.firstOrNull { it.isLocal }?.rank
    }

    TacticalMenuFrame(
        currentScreen = GameScreen.LEADERBOARD,
        state = state,
        onNavigate = onNavigate
    ) { isTablet ->
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "المتصدرون",
                onBack = onBack
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 24.dp else 16.dp, vertical = if (isTablet) 12.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 22.dp else 14.dp)
            ) {
                // بطاقة ترتيب اللاعب الحالي مع زر حفظ التقدم للضيوف
                NeonGlassCard(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .padding(bottom = 10.dp),
                    borderColor = CyberAmber.copy(alpha = 0.72f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TacticalSpotlight(
                            accentColor = CyberAmber,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(if (isTablet) 22.dp else 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = "الترتيب",
                                tint = CyberAmber,
                                modifier = Modifier.size(if (isTablet) 52.dp else 40.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (showGlobal) "ترتيبك العالمي" else "ترتيبك المحلي",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                            Text(
                                text = if (showGlobal) {
                                    myGlobalRank?.let { "#$it" } ?: "—"
                                } else {
                                    "#${state.rank}"
                                },
                                fontFamily = ChakraPetchFontFamily,
                                fontSize = if (isTablet) 46.sp else 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberAmber
                            )
                            Text(
                                text = state.playerName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.xpProgress },
                                color = NeonCyan,
                                trackColor = SurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "المستوى ${state.level} • ${state.xp} نقطة خبرة",
                                fontSize = 12.sp,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TacticalStatBadge("الفوز", "${state.totalWins}", CyberAmber, Modifier.weight(1f))
                                TacticalStatBadge("الإقصاءات", "${state.totalEliminations}", CyberGreen, Modifier.weight(1f))
                            }
                            if (!state.isGoogleSignedIn) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "تتصفح المتصدرين كضيف! سجّل بقوقل لحفظ ترتيبك عالمياً وإضافة الأصدقاء.",
                                    fontSize = 11.sp,
                                    color = CyberAmber,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OfficialGoogleSignInButton(
                                    text = "اربط بقوقل",
                                    isLoading = state.authLoading,
                                    testTag = "leaderboard_google_sign_in",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onGoogleSignIn
                                )
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "اللعب يبقى محلياً على شبكتك بدون إنترنت، والترتيب فقط يتزامن مع السيرفر.",
                                    fontSize = 10.sp,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // قائمة المتصدرين الحقيقية من السيرفر + تبويب الغرفة المحلية
                Column(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                        .padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BoardTabChip(
                            label = "السيرفر العالمي",
                            icon = Icons.Default.Public,
                            selected = showGlobal,
                            accent = CyberAmber,
                            testTag = "tab_global_leaderboard",
                            modifier = Modifier.weight(1f),
                            onClick = { showGlobal = true }
                        )
                        BoardTabChip(
                            label = "الغرفة المحلية",
                            icon = Icons.Default.Wifi,
                            selected = !showGlobal,
                            accent = NeonCyan,
                            testTag = "tab_local_leaderboard",
                            modifier = Modifier.weight(1f),
                            onClick = { showGlobal = false }
                        )
                        if (showGlobal) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .background(SurfaceElevated, RoundedCornerShape(10.dp))
                                    .border(1.dp, CyberAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                    .testTag("refresh_leaderboard_button")
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "تحديث المتصدرين",
                                    tint = CyberAmber
                                )
                            }
                        }
                    }

                    TacticalSectionHeader(
                        title = if (showGlobal) {
                            "أفضل اللاعبين الحقيقيين (${activeEntries.size})"
                        } else {
                            "نتائج الأجهزة المحلية (${activeEntries.size})"
                        },
                        accent = if (showGlobal) CyberAmber else NeonCyan
                    )

                    if (showGlobal && state.globalLeaderboardLoading && activeEntries.isEmpty()) {
                        NeonGlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = CyberAmber)
                                    Text(
                                        text = "جاري جلب قائمة المتصدرين من السيرفر...",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    } else if (showGlobal && state.globalLeaderboardError != null && activeEntries.isEmpty()) {
                        NeonGlassCard(modifier = Modifier.weight(1f).fillMaxWidth(), borderColor = Color(0xFFFF4D4F)) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = state.globalLeaderboardError,
                                    color = Color(0xFFFF4D4F),
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onRefresh)
                                        .padding(0.dp),
                                    color = CyberAmber,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "إعادة المحاولة",
                                        color = StudioInk,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(activeEntries, key = { "${showGlobal}_${it.id}" }) { entry ->
                                val rankColor = when (entry.rank) {
                                    1 -> CyberAmber
                                    2 -> NeonCyan
                                    3 -> CyberGreen
                                    else -> TextSecondary
                                }
                                val isFriend = entry.id in friendIds
                                NeonGlassCard(
                                    borderColor = if (entry.isLocal) NeonCyan else rankColor.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = if (isTablet) 18.dp else 14.dp, vertical = if (isTablet) 12.dp else 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (isTablet) 44.dp else 38.dp)
                                                .background(rankColor.copy(alpha = 0.2f), CircleShape)
                                                .border(1.4.dp, rankColor, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "#${entry.rank}",
                                                fontFamily = ChakraPetchFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (isTablet) 15.sp else 13.sp,
                                                color = rankColor
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (entry.isLocal) "${entry.name} (أنت)" else entry.name,
                                                style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "المستوى ${entry.level} • ${entry.xp} نقطة خبرة",
                                                fontSize = 12.sp,
                                                color = TextSecondary
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TacticalStatBadge("فوز", "${entry.wins}", CyberAmber)
                                            TacticalStatBadge("إقصاء", "${entry.eliminations}", CyberGreen)
                                            if (showGlobal && !entry.isLocal && state.isGoogleSignedIn) {
                                                IconButton(
                                                    onClick = { if (!isFriend) onAddFriend(entry) },
                                                    enabled = !isFriend,
                                                    modifier = Modifier
                                                        .background(
                                                            if (isFriend) CyberGreen.copy(alpha = 0.16f) else NeonCyan.copy(alpha = 0.18f),
                                                            CircleShape
                                                        )
                                                        .testTag("add_friend_${entry.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isFriend) Icons.Default.Check else Icons.Default.PersonAdd,
                                                        contentDescription = if (isFriend) "صديق مضاف" else "إضافة صديق",
                                                        tint = if (isFriend) CyberGreen else NeonCyan,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (activeEntries.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(SurfaceElevated.copy(alpha = 0.65f))
                                            .padding(22.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (showGlobal) {
                                                "لا يوجد لاعبون مسجلون على السيرفر بعد — كن أول من يسجل دخوله بقوقل ويتصدر!"
                                            } else {
                                                "العب جولات محلية ضد أصدقائك ليظهروا معك في قائمة المتصدرين."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp)
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) accent else SurfaceElevated,
        border = BorderStroke(1.3.dp, if (selected) accent else StudioInk.copy(alpha = 0.3f)),
        shape = shape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) StudioInk else TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = if (selected) StudioInk else TextPrimary,
                maxLines = 1
            )
        }
    }
}
