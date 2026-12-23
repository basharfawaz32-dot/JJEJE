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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BlasterLoadoutItem
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.LightWarsCatalog
import com.example.data.PowerUpType
import com.example.data.WeaponCategory
import com.example.ui.components.BlasterStudioImage
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalStatBadge
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioWeaponPad
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold
import java.util.Locale

@Composable
fun LoadoutScreen(
    state: GameUiState,
    onSelectBlaster: (String) -> Unit,
    onToggleFlashBang: (Boolean) -> Unit,
    onToggleCooldown: (Boolean) -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    var showOwnedOnly by remember { mutableStateOf(false) }
    val filteredWeapons = remember(selectedCategory, showOwnedOnly, state.unlockedBlasterIds) {
        LightWarsCatalog.blasters.filter { weapon ->
            val matchesOwned = !showOwnedOnly || weapon.id in state.unlockedBlasterIds
            val matchesCategory = selectedCategory == null || weapon.category == selectedCategory
            matchesOwned && matchesCategory
        }
    }
    val equipped = state.selectedBlaster

    TacticalMenuFrame(
        currentScreen = GameScreen.LOADOUT,
        state = state,
        onNavigate = onNavigate,
        backdropRes = R.drawable.img_armory_studio_bg
    ) { isTablet ->
        val hPad = if (isTablet) 22.dp else 14.dp
        val reloadSec = String.format(Locale.US, "%.1f", equipped.reloadMs / 1000f)

        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "الترسانة (${state.unlockedBlasterIds.size}/${LightWarsCatalog.blasters.size})",
                crates = state.pendingLootBoxes.size,
                onBack = onBack
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (isTablet) 12.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 18.dp else 12.dp)
            ) {
                // === عمود العرض الكبير للسلاح المجهز والأجهزة التكتيكية ===
                Column(
                    modifier = Modifier
                        .weight(if (isTablet) 0.40f else 0.38f)
                        .fillMaxHeight()
                        .then(if (!isTablet) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isTablet) 10.dp else 7.dp)
                ) {
                    NeonGlassCard(
                        modifier = (if (isTablet) Modifier.weight(1f) else Modifier.height(210.dp)).fillMaxWidth(),
                        borderColor = StudioInk,
                        backgroundColor = StudioWeaponPad
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (isTablet) 16.dp else 10.dp, vertical = if (isTablet) 12.dp else 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Text(
                                        text = "السلاح المجهّز • ${equipped.category.labelAr}",
                                        fontSize = if (isTablet) 11.sp else 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF4A505C)
                                    )
                                    Text(
                                        text = equipped.nameAr,
                                        style = if (isTablet) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = com.example.ui.theme.HudInk,
                                        maxLines = 1
                                    )
                                }
                                BroadcastTagPill(
                                    text = equipped.rarity.labelAr,
                                    backgroundColor = equipped.rarity.color,
                                    contentColor = BroadcastWhite
                                )
                            }

                            BlasterStudioImage(
                                blaster = equipped,
                                fillBackground = false,
                                padding = 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )

                            Text(
                                text = "${equipped.fireMode.labelAr} • ${equipped.featureAr}",
                                fontSize = if (isTablet) 11.sp else 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A505C),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TacticalStatBadge("الضرر", "${equipped.damage}", BroadcastRed, Modifier.weight(1f))
                                TacticalStatBadge("المعدل", "${equipped.rpm}", AlphaBlue, Modifier.weight(1f))
                                TacticalStatBadge("المخزن", "${equipped.magazineSize}", TungstenGold, Modifier.weight(1f))
                                TacticalStatBadge("التلقيم", "${reloadSec}ث", TacticalGreen, Modifier.weight(1f))
                            }
                        }
                    }

                    NeonActionButton(
                        text = "ورشة تعديل السلاح (القطع والطلاء والشعاع)",
                        accentColor = TungstenGold,
                        icon = Icons.Default.Build,
                        testTag = "open_gunsmith_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onNavigate(GameScreen.GUNSMITH) }
                    )

                    TacticalSectionHeader(title = "الأجهزة التكتيكية", accent = AlphaBlue)
                    TacticalEquipCard(
                        type = PowerUpType.FLASH_BANG,
                        totalCharges = PowerUpType.FLASH_BANG.defaultCharges + state.extraFlashBangCharges,
                        equipped = state.equipFlashBang,
                        testTag = "equip_flash_bang",
                        onToggle = onToggleFlashBang
                    )
                    TacticalEquipCard(
                        type = PowerUpType.COOLDOWN,
                        totalCharges = PowerUpType.COOLDOWN.defaultCharges + state.extraCooldownCharges,
                        equipped = state.equipCooldownDevice,
                        testTag = "equip_cooldown_device",
                        onToggle = onToggleCooldown
                    )
                }

                // === شبكة الـ 23 سلاحاً المصورة بالكامل ===
                Column(
                    modifier = Modifier
                        .weight(if (isTablet) 0.60f else 0.62f)
                        .fillMaxHeight()
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        item {
                            CategoryChip(
                                label = "الكل (${LightWarsCatalog.blasters.size})",
                                selected = selectedCategory == null && !showOwnedOnly,
                                testTag = "category_all",
                                onClick = {
                                    showOwnedOnly = false
                                    selectedCategory = null
                                }
                            )
                        }
                        item {
                            CategoryChip(
                                label = "أسلحتي (${state.unlockedBlasterIds.size})",
                                selected = showOwnedOnly,
                                testTag = "category_owned",
                                onClick = {
                                    showOwnedOnly = !showOwnedOnly
                                }
                            )
                        }
                        items(WeaponCategory.entries) { cat ->
                            val count = if (showOwnedOnly) {
                                LightWarsCatalog.blasters.count { it.category == cat && it.id in state.unlockedBlasterIds }
                            } else {
                                LightWarsCatalog.blasters.count { it.category == cat }
                            }
                            CategoryChip(
                                label = "${cat.labelAr} ($count)",
                                selected = selectedCategory == cat,
                                testTag = "category_${cat.name.lowercase()}",
                                onClick = { selectedCategory = cat }
                            )
                        }
                    }

                    if (filteredWeapons.isEmpty()) {
                        NeonGlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            borderColor = StudioBorder,
                            backgroundColor = StudioSurface
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "لا تملك أسلحة في هذه الفئة بعد — افتح الصناديق أو تقدّم في تذكرة الموسم!",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioMuted
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (isTablet) 220.dp else 186.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 8.dp)
                        ) {
                            items(filteredWeapons, key = { it.id }) { blaster ->
                                BlasterTierCard(
                                    blaster = blaster,
                                    unlocked = blaster.id in state.unlockedBlasterIds,
                                    selected = blaster.id == state.selectedBlasterId,
                                    isTablet = isTablet,
                                    onClick = { onSelectBlaster(blaster.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = SlantedPlateShape(7.dp)
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) BroadcastRed else StudioSurface,
        border = BorderStroke(1.5.dp, StudioInk),
        shape = shape
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 18.dp)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = if (selected) BroadcastWhite else StudioInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TacticalEquipCard(
    type: PowerUpType,
    totalCharges: Int,
    equipped: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit
) {
    NeonGlassCard(
        borderColor = if (equipped) StudioInk else StudioBorder,
        backgroundColor = StudioSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(if (equipped) BroadcastRed else StudioPanel, ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Bolt,
                    contentDescription = type.labelAr,
                    tint = if (equipped) BroadcastWhite else StudioInk,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.labelAr,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "الشحنات: $totalCharges",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = StudioMuted
                )
            }
            Switch(
                checked = equipped,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = BroadcastWhite,
                    checkedTrackColor = BroadcastRed,
                    uncheckedThumbColor = StudioInk,
                    uncheckedTrackColor = StudioPanel
                )
            )
        }
    }
}

@Composable
private fun BlasterTierCard(
    blaster: BlasterLoadoutItem,
    unlocked: Boolean,
    selected: Boolean,
    isTablet: Boolean,
    onClick: () -> Unit
) {
    val accent = blaster.rarity.color
    val borderCol = if (selected) BroadcastRed else StudioInk
    val extraNote = if (blaster.pelletCount > 1) " • ${blaster.pelletCount} شظايا" else ""
    NeonGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("blaster_${blaster.id}"),
        borderColor = borderCol,
        backgroundColor = if (selected) StudioSurface else StudioSurface
    ) {
        Column {
            // صورة السلاح عالية الدقة على خلفية الاستوديو المتطابقة
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTablet) 118.dp else 94.dp)
                    .background(StudioWeaponPad)
            ) {
                BlasterStudioImage(
                    blaster = blaster,
                    fillBackground = false,
                    padding = 6.dp,
                    isLocked = !unlocked,
                    modifier = Modifier.fillMaxSize()
                )
                // شارة الحالة
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(SlantedPlateShape(5.dp))
                        .background(
                            when {
                                selected -> BroadcastRed
                                unlocked -> com.example.ui.theme.HudInk
                                else -> StudioPanel
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        when {
                            selected -> Icon(Icons.Default.Check, null, tint = BroadcastWhite, modifier = Modifier.size(11.dp))
                            !unlocked -> Icon(Icons.Default.Lock, "مغلق", tint = StudioInk, modifier = Modifier.size(11.dp))
                        }
                        Text(
                            text = when {
                                selected -> "مُجهّز"
                                unlocked -> "اختيار"
                                else -> "صندوق"
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp,
                            color = if (selected || unlocked) BroadcastWhite else StudioInk
                        )
                    }
                }
                // شريط الندرة أسفل الصورة
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(accent)
                )
            }

            Column(modifier = Modifier.padding(if (isTablet) 11.dp else 9.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = blaster.nameAr,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isTablet) 16.sp else 14.sp,
                        color = StudioInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = blaster.rarity.labelAr,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = accent
                    )
                }
                Text(
                    text = "${blaster.fireMode.labelAr}$extraNote • مخزن ${blaster.magazineSize}",
                    fontSize = 10.sp,
                    color = StudioMuted,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LoadoutStatBar("ضرر ${blaster.damage}", (blaster.damage / 188f).coerceIn(0.05f, 1f), BroadcastRed, Modifier.weight(1f))
                    LoadoutStatBar("معدل ${blaster.rpm}", (blaster.rpm / 900f).coerceIn(0.05f, 1f), AlphaBlue, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LoadoutStatBar(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            label,
            fontFamily = BarlowCondensedFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = StudioInk,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { value },
            color = color,
            trackColor = StudioPanel,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
        )
    }
}
