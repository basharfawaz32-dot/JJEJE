package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.LightWarsCatalog
import com.example.data.LootRarity
import com.example.ui.components.BlasterStudioImage
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalSpotlight
import com.example.ui.components.hardBroadcastShadow
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioWeaponPad
import com.example.ui.theme.TacticalGreen

@Composable
fun CratesScreen(
    state: GameUiState,
    onClaimDaily: () -> Unit,
    onOpenBox: (LootRarity) -> Unit,
    onDismissReward: () -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val inf = rememberInfiniteTransition(label = "loot_anim")
    val shake by inf.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(90, easing = LinearEasing), RepeatMode.Reverse),
        label = "shake"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse"
    )
    val activeAccent = state.openingBoxRarity.color

    TacticalMenuFrame(
        currentScreen = GameScreen.LOOT_BOXES,
        state = state,
        onNavigate = onNavigate,
        backdropRes = R.drawable.img_broadcast_vault_bg
    ) { isTablet ->
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "صناديق الإمدادات",
                crates = state.pendingLootBoxes.size,
                onBack = onBack
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 28.dp else 18.dp, vertical = if (isTablet) 14.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 28.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // === منصة الصندوق عالية الدقة + نسب الندرة ===
                Column(
                    modifier = Modifier.weight(0.45f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier.size(if (isTablet) 268.dp else 174.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TacticalSpotlight(accentColor = activeAccent, modifier = Modifier.fillMaxSize())
                        val crateShape = ChamferedRectShape(topEndCut = 22.dp, bottomStartCut = 22.dp)
                        Box(
                            modifier = Modifier
                                .size(if (isTablet) 226.dp else 148.dp)
                                .rotate(if (state.isOpeningLootBox) shake else 0f)
                                .scale(if (state.isOpeningLootBox) 1.06f else pulse)
                                .hardBroadcastShadow(shape = crateShape, color = StudioInk, offsetX = 5.dp, offsetY = 5.dp, alpha = 0.22f)
                                .clip(crateShape)
                                .background(StudioWeaponPad)
                                .border(2.dp, StudioInk, crateShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_loot_crate),
                                contentDescription = "صندوق إمدادات",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (state.isOpeningLootBox) {
                                CircularProgressIndicator(
                                    color = activeAccent,
                                    modifier = Modifier.size(54.dp),
                                    strokeWidth = 5.dp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "نسب الحصول على الندرة",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = StudioInk
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LootRarity.entries.forEach { r ->
                            val chipShape = SlantedPlateShape(5.dp)
                            Column(
                                modifier = Modifier
                                    .clip(chipShape)
                                    .background(StudioSurface)
                                    .border(1.5.dp, r.color, chipShape)
                                    .padding(horizontal = if (isTablet) 12.dp else 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(r.labelAr, fontSize = 10.sp, fontWeight = FontWeight.Black, color = r.color)
                                Text(
                                    "${r.weight}%",
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = StudioInk
                                )
                            }
                        }
                    }
                }

                // === بطاقة المكافأة (مع صورة السلاح الحقيقية) أو قائمة الصناديق ===
                Column(
                    modifier = Modifier.weight(0.55f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    val reward = state.lastLootReward
                    if (reward != null) {
                        val c = reward.rarity.color
                        val unlockedWeapon = reward.unlockedBlasterId?.let { LightWarsCatalog.blasterById(it) }
                        NeonGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = StudioInk,
                            backgroundColor = StudioSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(if (isTablet) 24.dp else 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                BroadcastTagPill(
                                    text = "صندوق ${reward.rarity.labelAr}",
                                    backgroundColor = c,
                                    contentColor = BroadcastWhite
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                if (unlockedWeapon != null) {
                                    BlasterStudioImage(
                                        blaster = unlockedWeapon,
                                        padding = 12.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (isTablet) 150.dp else 108.dp)
                                            .clip(ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp))
                                            .border(1.5.dp, StudioInk, ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp))
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                } else {
                                    Icon(Icons.Default.Star, null, tint = c, modifier = Modifier.size(46.dp))
                                }
                                Text(
                                    text = reward.titleAr,
                                    style = if (isTablet) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Black,
                                    color = StudioInk,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = reward.subtitleAr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioMuted,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                NeonActionButton(
                                    text = "حسناً",
                                    accentColor = c,
                                    testTag = "dismiss_reward_button",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onDismissReward
                                )
                            }
                        }
                    } else {
                        NeonActionButton(
                            text = if (state.dailyLoginAvailable) "استلام صندوق الدخول اليومي" else "تم استلام صندوق اليوم",
                            accentColor = TacticalGreen,
                            icon = Icons.Default.CardGiftcard,
                            enabled = state.dailyLoginAvailable && !state.isOpeningLootBox,
                            testTag = "daily_crate_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onClaimDaily
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        if (state.pendingLootBoxes.isEmpty()) {
                            NeonGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(if (isTablet) 28.dp else 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Inventory2, null, tint = StudioMuted, modifier = Modifier.size(36.dp))
                                    Text("لا توجد صناديق في الانتظار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = StudioInk)
                                    Text(
                                        "ارفع مستواك باللعب أو عد غداً لاستلام صندوق الدخول اليومي وفتح أسلحة جديدة.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            TacticalSectionHeader(
                                title = "الصناديق المتاحة للفتح (${state.pendingLootBoxes.size})",
                                accent = activeAccent,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            LazyColumn(
                                modifier = Modifier.weight(1f, fill = false),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(state.pendingLootBoxes) { idx, rarity ->
                                    NeonActionButton(
                                        text = "فتح صندوق ${rarity.labelAr}",
                                        accentColor = rarity.color,
                                        icon = Icons.Default.Inventory2,
                                        enabled = !state.isOpeningLootBox,
                                        testTag = "open_box_$idx",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { onOpenBox(rarity) }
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
