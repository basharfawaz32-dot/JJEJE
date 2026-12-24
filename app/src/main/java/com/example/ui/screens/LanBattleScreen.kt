package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.ArenaViewfinder
import com.example.tracking.HybridTrackingEngine
import com.example.data.FireMode
import com.example.data.GameMode
import com.example.data.GameUiState
import com.example.data.PersonSightResult
import com.example.data.PowerUpType
import com.example.data.ReticleTargetStatus
import com.example.data.Team
import com.example.ui.components.BallisticBattleOverlay
import com.example.ui.components.BlasterWeaponView
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.PowerUpChip
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.StatusOverlays
import com.example.ui.components.formatMatchClock
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudGlass as SurfaceCard
import com.example.ui.theme.HudInk as VoidBg
import com.example.ui.theme.HudWhite as TextPrimary
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.TacticalMonoFontFamily
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TungstenGoldBright as TungstenGold
import kotlinx.coroutines.delay

/**
 * شاشة اللعب الجماعي الحقيقية (مطابقة لآلية Light Wars AR الأصلية):
 * - تم حذف كافة أسماء وعلامات اللاعبين الوهمية من الشاشة بالكامل!
 * - يوجّه اللاعب الكاميرا مباشرة نحو الشخص الحقيقي في نفس الغرفة.
 * - يستخدم كاشف وضعيات الإنسان المحلي (ML Kit Pose أوفلاين) لرصد الجسد والرأس
 *   واكتشاف الحواجز المادية (كنبة / جدار / طاولة / وسادة / يد) التي تحجب الرؤية وتمنع الإصابة.
 */
@Composable
fun LanBattleScreen(
    state: GameUiState,
    onFire: () -> Unit,
    onReload: () -> Unit,
    onDragLook: (Float, Float) -> Unit = { _, _ -> },
    onUsePowerUp: (PowerUpType) -> Unit,
    onColorTeamDetected: (Team?) -> Unit,
    onPersonSightUpdated: (PersonSightResult) -> Unit = {},
    onAdsChanged: (Boolean) -> Unit = {},
    onExit: () -> Unit
) {
    BackHandler { onExit() }
    val local = state.localLanPlayer
    val now = System.currentTimeMillis()
    val equipped = state.selectedBlaster
    val sight = state.personSight
    val isHeadshotLock = sight.status == ReticleTargetStatus.HEAD_LOCKED
    val isBodyLock = sight.status == ReticleTargetStatus.BODY_LOCKED
    val isBlockedByCover = sight.status == ReticleTargetStatus.BLOCKED_COVER
    val isAnyPersonLocked = isHeadshotLock || isBodyLock
    val slotNumber = state.aimedLanSlotNumber
    val isTargetLocked = isAnyPersonLocked && slotNumber > 0
    val isUnregisteredPerson = isAnyPersonLocked && slotNumber == 0

    var isFireHeld by remember { mutableStateOf(false) }
    var isAds by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { onAdsChanged(false) }
    }
    var inspectActive by remember { mutableStateOf(false) }
    val inspectProgress by animateFloatAsState(
        targetValue = if (inspectActive) 1f else 0f,
        animationSpec = tween(durationMillis = if (inspectActive) 650 else 280),
        label = "lan_inspect"
    )
    LaunchedEffect(inspectActive) {
        if (inspectActive) {
            delay(850L)
            inspectActive = false
        }
    }
    LaunchedEffect(isFireHeld, equipped.id, equipped.fireMode, state.isReloading, state.isOverheated) {
        if (isFireHeld && equipped.fireMode == FireMode.AUTO) {
            while (isFireHeld) {
                onFire()
                delay(equipped.fireRateMs.coerceAtLeast(60L))
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val isTablet = isTabletLayout(screenW, screenH)
        val fireSize = if (isTablet) 108.dp else 88.dp
        val reloadSize = if (isTablet) 58.dp else 50.dp

        // الكاميرا الحقيقية مع كشف الأشخاص والحواجز المادية أوفلاين
        ArenaViewfinder(
            cameraEnabled = state.cameraEnabled,
            enablePersonDetection = true,
            lowPowerMode = state.lowPowerMode,
            onColorTeamDetected = onColorTeamDetected,
            onPersonSightUpdated = onPersonSightUpdated,
            modifier = Modifier.fillMaxSize()
        )

        // أقواس تتبّع خفيفة حول جسم الشخص الحقيقي في الكاميرا فقط (بدون أي اسم وهمي!)
        if (sight.hasBox && state.cameraEnabled) {
            val slotColor = Color(HybridTrackingEngine.slotColorHex(slotNumber.coerceAtLeast(1)))
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val fullW = constraints.maxWidth.toFloat()
                val fullH = constraints.maxHeight.toFloat()
                val noTargetColor = TacticalTeal.copy(alpha = 0.45f)
                val unregisteredColor = Color(0xFF9AA3B2).copy(alpha = 0.85f)
                val blockedCoverColor = TungstenGold
                Canvas(modifier = Modifier.fillMaxSize().testTag("real_person_bracket")) {
                    val left = sight.boxLeftNorm * size.width
                    val top = sight.boxTopNorm * size.height
                    val right = sight.boxRightNorm * size.width
                    val bottom = sight.boxBottomNorm * size.height
                    val boxCol = when {
                        isBlockedByCover -> blockedCoverColor
                        isUnregisteredPerson -> unregisteredColor
                        isHeadshotLock && slotNumber > 0 -> Color(0xFFFFD166)
                        isBodyLock && slotNumber > 0 -> Color(0xFFFF3B30)
                        else -> noTargetColor
                    }
                    val corner = ((right - left) * 0.20f).coerceIn(14.dp.toPx(), 34.dp.toPx())
                    val sw = if (isTargetLocked) 3.2.dp.toPx() else 2.dp.toPx()
                    // زوايا التتبع الأربع النظيفة حول جسد الشخص الحقيقي فقط
                    drawLine(boxCol, Offset(left, top), Offset(left + corner, top), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(left, top), Offset(left, top + corner), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(right, top), Offset(right - corner, top), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(right, top), Offset(right, top + corner), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(left, bottom), Offset(left + corner, bottom), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(left, bottom), Offset(left, bottom - corner), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(right, bottom), Offset(right - corner, bottom), sw, StrokeCap.Round)
                    drawLine(boxCol, Offset(right, bottom), Offset(right, bottom - corner), sw, StrokeCap.Round)
                }
                if (slotNumber > 0) {
                    val badgeX = (sight.boxLeftNorm * fullW).toInt().coerceIn(8, (fullW - 72f).toInt().coerceAtLeast(8))
                    val badgeY = (sight.boxTopNorm * fullH).toInt().coerceIn(8, (fullH - 48f).toInt().coerceAtLeast(8))
                    Surface(
                        color = VoidBg.copy(alpha = 0.90f),
                        border = BorderStroke(1.5.dp, slotColor),
                        shape = SlantedPlateShape(4.dp),
                        modifier = Modifier
                            .offset { IntOffset(badgeX, badgeY) }
                            .testTag("lock_slot_badge")
                    ) {
                        Text(
                            text = "#$slotNumber",
                            fontFamily = BarlowCondensedFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = slotColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        BallisticBattleOverlay(
            bullets = state.activeBullets,
            impacts = state.activeImpacts,
            heat = state.heat,
            isOverheated = state.isOverheated,
            isReloading = state.isReloading,
            reloadProgress = state.reloadProgress,
            hitMarkerAlpha = state.hitMarkerAlpha,
            hitMarkerIsKill = state.hitMarkerIsKill,
            isLockedOn = isTargetLocked,
            isBlockedByCover = isBlockedByCover,
            isHeadshotLock = isHeadshotLock && isTargetLocked,
            floatingTexts = state.floatingTexts
        )

        BlasterWeaponView(
            weapon = equipped,
            muzzleFlashAlpha = state.muzzleFlashAlpha,
            customization = state.customization,
            firstPersonGrip = true,
            isAimedAtTarget = isTargetLocked,
            isAds = isAds,
            inspectProgress = inspectProgress,
            recoilKick = state.recoilKick,
            swayX = (state.roomYaw * 0.04f).coerceIn(-0.08f, 0.08f),
            swayY = (state.roomPitch * 0.04f).coerceIn(-0.08f, 0.08f),
            isReloading = state.isReloading,
            lowPowerMode = state.lowPowerMode,
            modifier = Modifier.fillMaxSize()
        )

        // الشريط العلوي
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExit,
                    modifier = Modifier
                        .background(SurfaceCard.copy(alpha = 0.85f), CircleShape)
                        .testTag("lan_exit_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "خروج", tint = TextPrimary)
                }

                if (state.matchConfig.mode.isTeamMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ScoreBadge("ألفا", state.alphaScore, TacticalTeal)
                        Text(
                            formatMatchClock(state.lanTimeRemainingSec),
                            fontFamily = TacticalMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = BroadcastWhite,
                            modifier = Modifier
                                .background(VoidBg.copy(alpha = 0.88f), SlantedPlateShape(5.dp))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                        ScoreBadge("برافو", state.bravoScore, SignalRed)
                    }
                } else {
                    Text(
                        formatMatchClock(state.lanTimeRemainingSec),
                        fontFamily = TacticalMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = BroadcastWhite,
                        modifier = Modifier
                            .background(VoidBg.copy(alpha = 0.88f), SlantedPlateShape(6.dp))
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    color = VoidBg.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, SurfaceBorder),
                    shape = SlantedPlateShape(5.dp)
                ) {
                    Text(
                        text = "${local?.eliminations ?: 0} إقصاء",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = TungstenGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = VoidBg.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, TungstenGold.copy(alpha = 0.6f)),
                shape = SlantedPlateShape(4.dp),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("lan_tracking_mode_badge")
            ) {
                Text(
                    text = state.trackingModeBadgeAr,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TungstenGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))

            // مؤشر خط الرؤية الحقيقي عبر الكاميرا (واضح، نظيف، بدون أي أسماء وهمية!)
            when {
                !state.cameraEnabled -> Surface(
                    color = VoidBg.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, TungstenGold),
                    shape = SlantedPlateShape(5.dp),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.VideocamOff, contentDescription = null, tint = TungstenGold, modifier = Modifier.size(16.dp))
                        Text("فعّل الكاميرا للتصويب على الخصوم الحقيقيين في الغرفة", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TungstenGold)
                    }
                }
                isBlockedByCover -> Surface(
                    color = VoidBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.2.dp, TungstenGold),
                    shape = SlantedPlateShape(5.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("cover_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = TungstenGold, modifier = Modifier.size(16.dp))
                        Text("محجوب بحاجز — الطلقات تُصدّ!", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = TungstenGold)
                    }
                }
                isUnregisteredPerson -> Surface(
                    color = VoidBg.copy(alpha = 0.90f),
                    border = BorderStroke(1.2.dp, Color(0xFF9AA3B2)),
                    shape = SlantedPlateShape(5.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("unregistered_person_banner")
                ) {
                    Text(
                        text = "شخص غير مسجّل — لن تُحسب إصابة",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFD5DCE6),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                isHeadshotLock && isTargetLocked -> Surface(
                    color = Color(0xFFFF3B30),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "تصويب رأس #$slotNumber — ضرر مضاعف!",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                isBodyLock && isTargetLocked -> Surface(
                    color = Color(0xFFFF3B30),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "خصم مسجّل #$slotNumber — أطلق!",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            state.killFeed.take(3).forEach { entry ->
                Text(
                    text = entry.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(entry.colorHex),
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .background(VoidBg.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        // عناصر التحكم السفلية
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val hp = local?.hp ?: state.matchConfig.maxHp
                val maxHp = local?.maxHp ?: state.matchConfig.maxHp
                val hudCardShape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp)
                Column(
                    modifier = Modifier
                        .width(if (isTablet) 220.dp else 168.dp)
                        .background(VoidBg.copy(alpha = 0.84f), hudCardShape)
                        .border(1.dp, (if (isBlockedByCover) TungstenGold else SurfaceBorder), hudCardShape)
                        .padding(if (isTablet) 11.dp else 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الصحة $hp/$maxHp",
                            fontFamily = TacticalMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hp < maxHp * 0.3f) SignalRed else BroadcastWhite
                        )
                        Icon(
                            imageVector = if (isBlockedByCover) Icons.Default.Block else Icons.Default.GpsFixed,
                            contentDescription = if (isBlockedByCover) "خط الرؤية محجوب" else "خط الرؤية",
                            tint = when {
                                isBlockedByCover -> TungstenGold
                                isTargetLocked -> SignalRed
                                else -> TextPrimary.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { (hp.toFloat() / maxHp).coerceIn(0f, 1f) },
                        color = if (hp < maxHp * 0.3f) SignalRed else BroadcastWhite,
                        trackColor = SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PowerUpType.entries.forEach { pu ->
                        val charges = state.powerUpCharges[pu] ?: 0
                        val onCd = now < (state.powerUpCooldownUntil[pu] ?: 0L)
                        PowerUpChip(pu, charges, onCd, onClick = { onUsePowerUp(pu) })
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = VoidBg.copy(alpha = 0.88f),
                        shape = ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp),
                        modifier = Modifier.border(
                            1.dp,
                            if (state.ammoInMag == 0) SignalRed else SurfaceBorder,
                            ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp)
                        )
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${state.ammoInMag}/${equipped.magazineSize}",
                                fontFamily = TacticalMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (state.ammoInMag == 0) SignalRed else BroadcastWhite
                            )
                            Text(equipped.fireMode.labelAr, fontSize = 9.sp, color = TextPrimary.copy(alpha = 0.8f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            modifier = Modifier
                                .size(reloadSize)
                                .clip(ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                                .clickable {
                                    isAds = !isAds
                                    onAdsChanged(isAds)
                                }
                                .testTag("lan_ads_button"),
                            color = if (isAds) TungstenGold else SurfaceCard.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, if (isAds) BroadcastWhite else SurfaceBorder),
                            shape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CenterFocusStrong,
                                    contentDescription = "منظار التصويب ADS",
                                    tint = if (isAds) VoidBg else TextPrimary,
                                    modifier = Modifier.size(if (isTablet) 24.dp else 20.dp)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(reloadSize)
                                .clip(ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                                .clickable { inspectActive = true }
                                .testTag("lan_inspect_button"),
                            color = SurfaceCard.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, SurfaceBorder),
                            shape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Visibility,
                                    contentDescription = "فحص السلاح",
                                    tint = TacticalTeal,
                                    modifier = Modifier.size(if (isTablet) 24.dp else 20.dp)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(reloadSize)
                                .clip(ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                                .clickable(enabled = !state.isReloading && state.ammoInMag < equipped.magazineSize, onClick = onReload)
                                .testTag("lan_reload_button"),
                            color = SurfaceCard.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, SurfaceBorder),
                            shape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "تلقيم",
                                    tint = if (state.ammoInMag < equipped.magazineSize) TungstenGold else TextPrimary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(if (isTablet) 26.dp else 22.dp)
                                )
                            }
                        }
                    }
                }

                val fireShape = ChamferedRectShape(topStartCut = 18.dp, topEndCut = 18.dp, bottomEndCut = 18.dp, bottomStartCut = 18.dp)
                val fireFill = when {
                    state.isOverheated || state.isReloading || local?.isEliminated == true -> SurfaceCard
                    isBlockedByCover -> TungstenGold
                    isTargetLocked -> SignalRed
                    else -> BroadcastWhite
                }
                val fireTint = when {
                    state.isOverheated || state.isReloading -> SignalRed
                    isTargetLocked -> BroadcastWhite
                    else -> VoidBg
                }
                Box(
                    modifier = Modifier
                        .size(fireSize)
                        .clip(fireShape)
                        .background(fireFill)
                        .border(2.dp, if (isTargetLocked) BroadcastWhite else SignalRed, fireShape)
                        .pointerInput(local?.isEliminated) {
                            if (local?.isEliminated != true) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    isFireHeld = true
                                    onFire()
                                    waitForUpOrCancellation()
                                    isFireHeld = false
                                }
                            }
                        }
                        .testTag("lan_fire_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (isBlockedByCover) Icons.Default.Shield else Icons.Default.GpsFixed,
                            contentDescription = "إطلاق",
                            tint = fireTint,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = when {
                                state.isReloading -> "تلقيم"
                                state.isOverheated -> "سخونة!"
                                isBlockedByCover -> "محجوب"
                                else -> "إطلاق"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = fireTint
                        )
                    }
                }
            }
        }

        if (local?.isEliminated == true) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBg.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "تم إقصاؤك",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = SignalRed
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "العودة خلال ${local.respawnRemainingSec} ث",
                        fontFamily = BarlowCondensedFontFamily,
                        style = MaterialTheme.typography.headlineMedium,
                        color = BroadcastWhite
                    )
                }
            }
        }

        val mySlotColor = Color(HybridTrackingEngine.slotColorHex((local?.slotNumber ?: 1).coerceAtLeast(1)))
        StatusOverlays(
            damageFlashAlpha = state.damageFlashAlpha,
            isFlashed = local?.isFlashed == true,
            hasShield = false,
            beaconColor = mySlotColor,
            countdownValue = state.countdownValue,
            hitBeaconAlpha = state.hitBeaconAlpha
        )
    }
}

@Composable
private fun ScoreBadge(label: String, score: Int, color: Color) {
    Surface(
        color = VoidBg.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.75f)),
        shape = SlantedPlateShape(5.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
            Text(
                "$score",
                fontFamily = BarlowCondensedFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = BroadcastWhite
            )
        }
    }
}
