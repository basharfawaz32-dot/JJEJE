package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.CyberArenaBackdrop
import com.example.data.GameMode
import com.example.data.MatchResultSummary
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.TacticalSpotlight
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MatchResultScreen(
    result: MatchResultSummary,
    onRematch: () -> Unit,
    onBackToLobby: () -> Unit,
    onGoHome: () -> Unit
) {
    BackHandler { onGoHome() }
    val heroAccent = if (result.victory) CyberAmber else NeonMagenta

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)
        CyberArenaBackdrop()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (isTablet) 36.dp else 22.dp, vertical = if (isTablet) 24.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 28.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // العمود الأول: النتيجة والمكافآت وأزرار التنقل
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(if (isTablet) 128.dp else 96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TacticalSpotlight(
                            accentColor = heroAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = "النتيجة",
                            tint = heroAccent,
                            modifier = Modifier.size(if (isTablet) 76.dp else 58.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = result.winningLabelAr,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = heroAccent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(NeonCyan.copy(alpha = 0.18f))
                            .border(1.dp, NeonCyan, RoundedCornerShape(50))
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "+${result.xpEarned} نقطة خبرة" + if (result.leveledUp) "  •  ارتقاء بالمستوى!" else "",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }

                    if (result.lootBoxEarnedRarity != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val rc = result.lootBoxEarnedRarity.color
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(rc.copy(alpha = 0.18f))
                                .border(1.5.dp, rc, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = rc, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "حصلت على صندوق ${result.lootBoxEarnedRarity.labelAr}!",
                                fontWeight = FontWeight.Bold,
                                color = rc
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    NeonActionButton(
                        text = if (result.mode == GameMode.SOLO) "العب مجدداً" else "الغرفة",
                        accentColor = CyberGreen,
                        icon = Icons.Default.Replay,
                        testTag = "result_rematch_button",
                        modifier = Modifier.weight(1f),
                        onClick = { if (result.mode == GameMode.SOLO) onRematch() else onBackToLobby() }
                    )
                    NeonActionButton(
                        text = "الرئيسية",
                        accentColor = NeonCyan,
                        icon = Icons.Default.Home,
                        testTag = "result_home_button",
                        modifier = Modifier.weight(1f),
                        onClick = onGoHome
                    )
                }
            }

            // العمود الثاني: تفاصيل الجولة أو جدول اللاعبين
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                if (result.mode == GameMode.SOLO) {
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = NeonCyan
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("الموجة", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${result.soloWaveReached}",
                                    fontFamily = ChakraPetchFontFamily,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeonCyan
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("النقاط", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${result.soloScore}",
                                    fontFamily = ChakraPetchFontFamily,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberAmber
                                )
                            }
                        }
                    }
                } else {
                    NeonGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "جدول النتائج",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(result.players, key = { _, p -> p.id }) { idx, p ->
                                    val isMe = p.id == result.localPlayerId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isMe) NeonCyan.copy(alpha = 0.16f) else SurfaceElevated.copy(alpha = 0.65f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            fontFamily = ChakraPetchFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (idx == 0) CyberAmber else TextSecondary,
                                            modifier = Modifier.width(30.dp)
                                        )
                                        Text(
                                            text = if (isMe) "${p.name} (أنت)" else p.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${p.eliminations} إقصاء",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CyberGreen
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "${p.deaths} خسارة",
                                            fontSize = 12.sp,
                                            color = NeonMagenta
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
