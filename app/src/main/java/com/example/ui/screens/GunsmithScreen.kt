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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AttachmentSlot
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.GunsmithCatalog
import com.example.data.GunsmithItem
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.Gunsmith3DPreview
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.tacticalCornerTicks
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioWeaponPad
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright
import java.util.Locale

@Composable
fun GunsmithScreen(
    state: GameUiState,
    onEquipItem: (AttachmentSlot, String) -> Unit,
    onResetFactory: () -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var selectedSlot by remember { mutableStateOf(AttachmentSlot.OPTIC) }
    val slotItems = remember(selectedSlot) { GunsmithCatalog.itemsForSlot(selectedSlot) }
    val base = state.baseSelectedBlaster
    val effective = state.selectedBlaster
    val finish = state.activeFinish
    val beam = state.activeBeam
    val charm = state.activeCharm
    val tagCard = state.activeTagCard

    TacticalMenuFrame(
        currentScreen = GameScreen.GUNSMITH,
        state = state,
        onNavigate = onNavigate,
        backdropRes = R.drawable.img_gunsmith_bg
    ) { isTablet ->
        val hPad = if (isTablet) 22.dp else 14.dp
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "ورشة التعديل • ${base.nameAr}",
                crates = state.pendingLootBoxes.size,
                onBack = onBack
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (isTablet) 12.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 18.dp else 12.dp)
            ) {
                // === العمود الأيسر: منصة عرض السلاح + الطلاء + الشعاع + المقارنة الحية ===
                NeonGlassCard(
                    modifier = Modifier
                        .weight(if (isTablet) 0.48f else 0.45f)
                        .fillMaxHeight(),
                    borderColor = finish?.accent ?: effective.rarity.color
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(if (isTablet) 18.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = base.nameAr,
                                    fontSize = if (isTablet) 24.sp else 19.sp,
                                    fontWeight = FontWeight.Black,
                                    color = StudioInk
                                )
                                Text(
                                    text = "${base.category.labelAr} • ${finish?.nameAr ?: "تشطيب المصنع"}",
                                    fontSize = 11.sp,
                                    color = StudioMuted
                                )
                            }
                            if (charm != null && charm.id != "charm_none") {
                                BroadcastTagPill(
                                    text = charm.nameAr,
                                    backgroundColor = HudInk,
                                    contentColor = TungstenGoldBright
                                )
                            }
                        }

                        // منصة عرض السلاح مع لون الطلاء وحزمة شعاع الليزر المخصصة
                        val stageShape = ChamferedRectShape(topEndCut = 16.dp, bottomStartCut = 16.dp)
                        val stageBg = if (finish == null || finish.id == "finish_factory") {
                            StudioWeaponPad
                        } else {
                            finish.color.copy(alpha = 0.24f).compositeOverWarmStone()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isTablet) 200.dp else 128.dp)
                                .clip(stageShape)
                                .background(stageBg)
                                .border(2.dp, finish?.accent ?: StudioInk, stageShape)
                                .tacticalCornerTicks(finish?.accent ?: BroadcastRed, tickLength = 14.dp, strokeWidth = 2.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Gunsmith3DPreview(
                                weapon = effective,
                                customization = state.customization,
                                autoSpin = !state.lowPowerMode,
                                interactive = true,
                                lowPowerMode = state.lowPowerMode,
                                modifier = Modifier.fillMaxSize()
                            )
                            Text(
                                text = "3D • اسحب للتدوير",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = BroadcastWhite,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .background(HudInk.copy(alpha = 0.72f), SlantedPlateShape(4.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                            // معاينة شعاع الليزر المخصص أسفل المنصة
                            val beamColor = Color(effective.bulletColorHex)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, beamColor, Color.White, beamColor, Color.Transparent)
                                        )
                                    )
                            )
                            if (beam != null) {
                                Text(
                                    text = "شعاع: ${beam.nameAr}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BroadcastWhite,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .background(HudInk.copy(alpha = 0.88f), SlantedPlateShape(4.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // معاينة بطاقة التعريف (Tag Card)
                        if (tagCard != null) {
                            val cardShape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(tagCard.color)
                                    .border(1.5.dp, tagCard.accent, cardShape)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = when (tagCard.id) {
                                            "card_champion" -> Icons.Default.Star
                                            "card_volt" -> Icons.Default.Bolt
                                            "card_phantom" -> Icons.Default.AutoAwesome
                                            else -> Icons.Default.Shield
                                        },
                                        contentDescription = null,
                                        tint = tagCard.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(state.playerName, fontSize = 13.sp, fontWeight = FontWeight.Black, color = BroadcastWhite)
                                        Text("بطاقة: ${tagCard.nameAr}", fontSize = 10.sp, color = tagCard.accent)
                                    }
                                }
                                Text(
                                    text = "LV.${state.level}",
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BroadcastWhite
                                )
                            }
                        }

                        // مقارنة المواصفات الفعلية قبل وبعد التركيب
                        TacticalSectionHeader(title = "مواصفات المعركة الفعلية", accent = BroadcastRed)
                        EffectiveStatRow(
                            label = "الضرر",
                            baseText = "${base.damage}",
                            newText = "${effective.damage}",
                            improved = effective.damage > base.damage,
                            progress = (effective.damage / 190f).coerceIn(0.08f, 1f),
                            color = BroadcastRed
                        )
                        EffectiveStatRow(
                            label = "المخزن",
                            baseText = "${base.magazineSize}",
                            newText = "${effective.magazineSize}",
                            improved = effective.magazineSize > base.magazineSize,
                            progress = (effective.magazineSize / 52f).coerceIn(0.08f, 1f),
                            color = AlphaBlue
                        )
                        EffectiveStatRow(
                            label = "التلقيم",
                            baseText = "${String.format(Locale.US, "%.2f", base.reloadMs / 1000f)}ث",
                            newText = "${String.format(Locale.US, "%.2f", effective.reloadMs / 1000f)}ث",
                            improved = effective.reloadMs < base.reloadMs,
                            progress = (1f - (effective.reloadMs / 3200f)).coerceIn(0.12f, 1f),
                            color = TacticalGreen
                        )
                        EffectiveStatRow(
                            label = "معدل الإطلاق",
                            baseText = "${base.rpm}",
                            newText = "${effective.rpm}",
                            improved = effective.rpm > base.rpm,
                            progress = (effective.rpm / 950f).coerceIn(0.08f, 1f),
                            color = TungstenGold
                        )

                        NeonActionButton(
                            text = "استعادة إعدادات المصنع",
                            accentColor = StudioInk,
                            icon = Icons.Default.Refresh,
                            testTag = "gunsmith_reset_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onResetFactory
                        )
                    }
                }

                // === العمود الأيمن: فئات القطع وقائمة التعديل ===
                Column(
                    modifier = Modifier
                        .weight(if (isTablet) 0.52f else 0.55f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(AttachmentSlot.entries) { slot ->
                            val active = slot == selectedSlot
                            val chipShape = SlantedPlateShape(6.dp)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(chipShape)
                                    .background(if (active) BroadcastRed else StudioSurface)
                                    .border(1.4.dp, if (active) StudioInk else StudioBorder, chipShape)
                                    .clickable { selectedSlot = slot }
                                    .testTag("gunsmith_slot_${slot.name.lowercase()}")
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = slot.shortAr,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (active) BroadcastWhite else StudioInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = selectedSlot.labelAr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = StudioInk
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(slotItems, key = { it.id }) { item ->
                            val isEquipped = state.customization.idForSlot(selectedSlot) == item.id
                            val isUnlocked = GunsmithCatalog.isUnlocked(item, state.unlockedCosmetics, state.level)
                            GunsmithPartCard(
                                item = item,
                                equipped = isEquipped,
                                unlocked = isUnlocked,
                                onClick = { onEquipItem(selectedSlot, item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Color.compositeOverWarmStone(): Color {
    val bg = Color(0xFFE5E0D6)
    val a = alpha
    return Color(
        red = red * a + bg.red * (1f - a),
        green = green * a + bg.green * (1f - a),
        blue = blue * a + bg.blue * (1f - a),
        alpha = 1f
    )
}

@Composable
private fun EffectiveStatRow(
    label: String,
    baseText: String,
    newText: String,
    improved: Boolean,
    progress: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioMuted)
            Text(
                text = if (improved) "$baseText → $newText" else newText,
                fontFamily = BarlowCondensedFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = if (improved) TacticalGreen else StudioInk
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = if (improved) TacticalGreen else color,
            trackColor = StudioPanel,
            modifier = Modifier.fillMaxWidth().height(5.dp)
        )
    }
}

@Composable
private fun GunsmithPartCard(
    item: GunsmithItem,
    equipped: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp)
    Surface(
        color = when {
            equipped -> HudInk
            unlocked -> StudioSurface
            else -> StudioPanel.copy(alpha = 0.72f)
        },
        shape = shape,
        border = BorderStroke(
            width = if (equipped) 2.dp else 1.2.dp,
            color = when {
                equipped -> TungstenGoldBright
                unlocked -> item.rarity.color.copy(alpha = 0.75f)
                else -> StudioBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("gunsmith_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // عينة اللون/القطعة
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        if (item.slot == AttachmentSlot.FINISH || item.slot == AttachmentSlot.BEAM || item.slot == AttachmentSlot.TAG_CARD) item.color
                        else item.rarity.color.copy(alpha = 0.22f),
                        CircleShape
                    )
                    .border(2.dp, if (equipped) TungstenGoldBright else item.accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !unlocked -> Icon(Icons.Default.Lock, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(16.dp))
                    equipped -> Icon(Icons.Default.Check, contentDescription = null, tint = if (item.slot == AttachmentSlot.BEAM) HudInk else TungstenGoldBright, modifier = Modifier.size(18.dp))
                    else -> {}
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.nameAr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = if (equipped) BroadcastWhite else StudioInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.rarity.labelAr,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = item.rarity.color
                    )
                }
                Text(
                    text = item.statSummaryAr,
                    fontSize = 11.sp,
                    color = if (equipped) BroadcastWhite.copy(alpha = 0.80f) else StudioMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .background(
                        when {
                            equipped -> TungstenGoldBright
                            !unlocked -> StudioBorder
                            else -> TacticalGreen
                        },
                        SlantedPlateShape(4.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = when {
                        equipped -> "مركّب"
                        !unlocked -> "مستوى ${item.requiredLevel}"
                        else -> "تركيب"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = when {
                        equipped -> HudInk
                        !unlocked -> StudioInk
                        else -> BroadcastWhite
                    }
                )
            }
        }
    }
}
