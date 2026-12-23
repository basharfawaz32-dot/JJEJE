package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.SeasonPassCatalog
import com.example.data.SeasonPassTier
import com.example.data.SeasonRewardType
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.hardBroadcastShadow
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright

@Composable
fun SeasonPassScreen(
    state: GameUiState,
    onClaimTier: (Int) -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val claimableCount = state.claimableSeasonRewards
    val maxTier = SeasonPassCatalog.tiers.size

    TacticalMenuFrame(
        currentScreen = GameScreen.SEASON_PASS,
        state = state,
        onNavigate = onNavigate,
        backdropRes = R.drawable.img_season_pass_bg
    ) { isTablet ->
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = SeasonPassCatalog.SEASON_TITLE_AR,
                crates = state.pendingLootBoxes.size,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = if (isTablet) 14.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTablet) 16.dp else 10.dp)
            ) {
                // لوحة رأس الموسم وتقدم المستوى
                NeonGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTablet) 24.dp else 14.dp),
                    borderColor = TungstenGold
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTablet) 22.dp else 14.dp, vertical = if (isTablet) 16.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isTablet) 66.dp else 52.dp)
                                .background(BroadcastRed, ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("مستوى", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BroadcastWhite.copy(alpha = 0.85f))
                                Text(
                                    "${state.level}",
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontSize = if (isTablet) 28.sp else 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BroadcastWhite
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = SeasonPassCatalog.SEASON_SUBTITLE_AR,
                                    fontSize = if (isTablet) 15.sp else 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = StudioInk
                                )
                                BroadcastTagPill(
                                    text = "خبرة ${state.xp}/${state.xpForNextLevel}",
                                    backgroundColor = HudInk,
                                    contentColor = TungstenGoldBright
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.xpProgress },
                                color = BroadcastRed,
                                trackColor = StudioPanel,
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                            LinearProgressIndicator(
                                progress = { (state.claimedSeasonTiers.size.toFloat() / maxTier).coerceIn(0f, 1f) },
                                color = TacticalGreen,
                                trackColor = StudioPanel,
                                modifier = Modifier.fillMaxWidth().height(5.dp)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${state.claimedSeasonTiers.size}/$maxTier",
                                fontFamily = BarlowCondensedFontFamily,
                                fontSize = if (isTablet) 26.sp else 20.sp,
                                fontWeight = FontWeight.Black,
                                color = StudioInk
                            )
                            Text(
                                text = if (claimableCount > 0) "$claimableCount جاهزة" else "مكافآت مستلمة",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = if (claimableCount > 0) BroadcastRed else StudioMuted
                            )
                        }
                    }
                }

                // مسار مستويات التذكرة الأفقي
                LazyRow(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = if (isTablet) 24.dp else 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isTablet) 14.dp else 10.dp)
                ) {
                    items(SeasonPassCatalog.tiers, key = { it.tier }) { tier ->
                        val claimed = tier.tier in state.claimedSeasonTiers
                        val unlocked = state.level >= tier.requiredLevel
                        SeasonTierCard(
                            tier = tier,
                            claimed = claimed,
                            unlocked = unlocked,
                            isTablet = isTablet,
                            onClaim = { onClaimTier(tier.tier) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonTierCard(
    tier: SeasonPassTier,
    claimed: Boolean,
    unlocked: Boolean,
    isTablet: Boolean,
    onClaim: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 16.dp, bottomStartCut = 16.dp)
    val accent = when {
        claimed -> TacticalGreen
        unlocked -> TungstenGoldBright
        else -> tier.rarity.color
    }
    Surface(
        color = if (unlocked && !claimed) HudInk else StudioSurface,
        shape = shape,
        border = BorderStroke(if (unlocked && !claimed) 2.5.dp else 1.5.dp, if (unlocked && !claimed) TungstenGoldBright else StudioBorder),
        modifier = Modifier
            .width(if (isTablet) 220.dp else 184.dp)
            .fillMaxHeight()
            .hardBroadcastShadow(shape = shape, color = StudioInk, offsetX = 4.dp, offsetY = 4.dp, alpha = 0.16f)
            .testTag("season_tier_${tier.tier}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isTablet) 16.dp else 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(accent, SlantedPlateShape(5.dp))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "#${tier.tier}",
                        fontFamily = BarlowCondensedFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = HudInk
                    )
                }
                Text(
                    text = tier.rarity.labelAr,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = tier.rarity.color
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTablet) 76.dp else 56.dp)
                        .clip(ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp))
                        .background(tier.rarity.color.copy(alpha = 0.18f))
                        .border(1.5.dp, tier.rarity.color, ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when (tier.rewardType) {
                        SeasonRewardType.LOOT_BOX -> Icons.Default.CardGiftcard
                        SeasonRewardType.XP_BOOST -> Icons.Default.Bolt
                        SeasonRewardType.GADGET_CHARGE -> Icons.Default.AutoAwesome
                        SeasonRewardType.BLASTER_UNLOCK -> Icons.Default.Inventory2
                        SeasonRewardType.COSMETIC_ITEM -> Icons.Default.WorkspacePremium
                    }
                    Icon(
                        imageVector = if (claimed) Icons.Default.CheckCircle else icon,
                        contentDescription = tier.titleAr,
                        tint = if (claimed) TacticalGreen else tier.rarity.color,
                        modifier = Modifier.size(if (isTablet) 38.dp else 28.dp)
                    )
                }

                Text(
                    text = tier.titleAr,
                    fontSize = if (isTablet) 15.sp else 13.sp,
                    fontWeight = FontWeight.Black,
                    color = if (unlocked && !claimed) BroadcastWhite else StudioInk,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tier.subtitleAr,
                    fontSize = 11.sp,
                    color = if (unlocked && !claimed) BroadcastWhite.copy(alpha = 0.78f) else StudioMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                claimed -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TacticalGreen.copy(alpha = 0.18f), SlantedPlateShape(6.dp))
                            .border(1.dp, TacticalGreen, SlantedPlateShape(6.dp))
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("تم الاستلام ✓", fontSize = 12.sp, fontWeight = FontWeight.Black, color = TacticalGreen)
                    }
                }
                unlocked -> {
                    NeonActionButton(
                        text = "استلام المكافأة",
                        accentColor = TungstenGoldBright,
                        testTag = "claim_tier_${tier.tier}",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onClaim
                    )
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioPanel, SlantedPlateShape(6.dp))
                            .border(1.dp, StudioBorder, SlantedPlateShape(6.dp))
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("يتطلب مستوى ${tier.requiredLevel}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioMuted)
                    }
                }
            }
        }
    }
}
