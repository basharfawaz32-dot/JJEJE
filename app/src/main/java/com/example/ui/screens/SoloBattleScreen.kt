package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.camera.ArenaViewfinder
import com.example.data.BossCorePerk
import com.example.data.FireMode
import com.example.data.GameUiState
import com.example.data.PowerUpType
import com.example.data.SoloBossCatalog
import com.example.ui.components.BallisticBattleOverlay
import com.example.ui.components.BlasterWeaponView
import com.example.ui.components.BossCorePerkOverlay
import com.example.ui.components.CompanionDrone3DView
import com.example.ui.components.Drone3DView
import com.example.ui.components.DroneWreckView
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.PowerUpChip
import com.example.ui.components.RoomDropBadge
import com.example.ui.components.RoomRadar360Strip
import com.example.ui.components.StatusOverlays
import com.example.ui.components.formatMatchClock
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.HudGlass as SurfaceCard
import com.example.ui.theme.HudInk as VoidBg
import com.example.ui.theme.HudWhite as TextPrimary
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright as CyberAmber
import kotlinx.coroutines.delay

@Composable
fun SoloBattleScreen(
    state: GameUiState,
    onFire: () -> Unit,
    onReload: () -> Unit,
    onDragLook: (Float, Float) -> Unit,
    onUsePowerUp: (PowerUpType) -> Unit,
    onRecenter: () -> Unit = {},
    onCollectDrop: (Long) -> Unit = {},
    onSelectBossCorePerk: (BossCorePerk) -> Unit = {},
    onExit: () -> Unit
) {
    BackHandler { onExit() }
    val now = System.currentTimeMillis()
    val equipped = state.selectedBlaster
    val recoilOffsetY by animateDpAsState(targetValue = (state.recoilKick * 22f).dp, label = "recoil")
    val activeBoss = state.soloDrones.firstOrNull { it.isBoss }
    val isAimedAtTarget = state.aimedDroneId != null

    var isFireHeld by remember { mutableStateOf(false) }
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
        val weaponW = (screenW * if (isTablet) 0.30f else 0.27f).coerceIn(185.dp, 360.dp)
        val weaponH = (screenH * if (isTablet) 0.24f else 0.26f).coerceIn(86.dp, 165.dp)
        val fireSize = if (isTablet) 108.dp else 88.dp
        val reloadSize = if (isTablet) 58.dp else 50.dp

        ArenaViewfinder(cameraEnabled = state.cameraEnabled, modifier = Modifier.fillMaxSize())

        // السحب باليد يدير كاميرا الغرفة لتوجيه النقطة المركزية بدقة فوق الدرون (بدون إطلاق عشوائي)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragLook(dragAmount.x / size.width, dragAmount.y / size.height)
                    }
                }
        )

        // شبكة أرضية الغرفة ثلاثية الأبعاد + ظلال الدرونات والحطام الساقطة على الأرضية الحقيقية
        val gridCyan = NeonCyan
        val bossAmber = CyberAmber
        val bossMagenta = NeonMagenta
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * (0.48f - state.roomPitch * 0.42f).coerceIn(0.28f, 0.68f)
            val vanishX = w * (0.50f - state.roomYaw * 0.55f)
            val gridAlpha = if (state.cameraEnabled) 0.14f else 0.28f

            // خطوط منظور أرضية الغرفة تتجاوب مع حركة الكاميرا/الجيروسكوب
            for (i in -4..4) {
                val bottomX = w * (0.5f + i * 0.18f - state.roomYaw * 0.28f)
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, gridCyan.copy(alpha = gridAlpha)),
                        startY = horizonY,
                        endY = h
                    ),
                    start = Offset(vanishX, horizonY),
                    end = Offset(bottomX, h),
                    strokeWidth = 1.4f
                )
            }
            for (k in 1..4) {
                val t = (k / 4.2f)
                val y = horizonY + (h - horizonY) * (t * t)
                drawLine(
                    color = gridCyan.copy(alpha = gridAlpha * (0.4f + t * 0.6f)),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.2f
                )
            }

            // ظلال الدرونات المُسقَطة فعلياً على أرضية الغرفة + خط ارتفاع خفيف
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            state.soloDrones.forEach { d ->
                if (!d.inView) return@forEach
                val sx = d.screenXNorm * w
                val sy = d.screenYNorm * h
                val fx = d.floorScreenXNorm * w
                val fy = d.floorScreenYNorm * h
                val closeness = (1.15f - d.altitudeRatio * 0.65f).coerceIn(0.45f, 1.15f)
                val shadowW = (if (d.isBoss) 118f else 74f) * d.screenScale * closeness
                val shadowH = shadowW * 0.26f
                val shadowAlpha = (0.18f + (1f - d.altitudeRatio) * 0.34f).coerceIn(0.16f, 0.54f)

                drawLine(
                    color = (if (d.isBoss) bossAmber else gridCyan).copy(alpha = 0.18f),
                    start = Offset(sx, sy + shadowH * 0.5f),
                    end = Offset(fx, fy),
                    strokeWidth = 1.4f,
                    pathEffect = dashEffect
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = shadowAlpha), Color.Transparent),
                        center = Offset(fx, fy),
                        radius = shadowW * 0.6f
                    ),
                    topLeft = Offset(fx - shadowW * 0.5f, fy - shadowH * 0.5f),
                    size = Size(shadowW, shadowH)
                )
                drawOval(
                    color = (if (d.isBoss) bossMagenta else gridCyan).copy(alpha = 0.22f * closeness),
                    topLeft = Offset(fx - shadowW * 0.42f, fy - shadowH * 0.42f),
                    size = Size(shadowW * 0.84f, shadowH * 0.84f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4f)
                )
            }

            // ظلال حطام الدرونات الساقطة (تكبر وتغمق كلما اقتربت من الأرضية قبل الانفجار)
            state.activeWrecks.forEach { wr ->
                if (!wr.inView) return@forEach
                val fx = wr.floorScreenXNorm * w
                val fy = wr.floorScreenYNorm * h
                val nearFloor = (1f - ((0.46f - wr.worldY) / 0.8f)).coerceIn(0.25f, 1f)
                val sw = (if (wr.isBoss) 128f else 82f) * wr.screenScale * nearFloor
                val sh = sw * 0.28f
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF4D00).copy(alpha = 0.45f * nearFloor), Color.Black.copy(alpha = 0.55f * nearFloor), Color.Transparent),
                        center = Offset(fx, fy),
                        radius = sw * 0.62f
                    ),
                    topLeft = Offset(fx - sw * 0.5f, fy - sh * 0.5f),
                    size = Size(sw, sh)
                )
            }
        }

        // رسم الدرونات ثلاثية الأبعاد مرتّبة من الأبعد للأقرب داخل الغرفة
        state.soloDrones
            .sortedBy { it.zDepth }
            .forEach { drone ->
                val baseSize = if (drone.isBoss) 148f else 98f
                val displaySize = (baseSize * drone.screenScale).coerceIn(46f, 200f)
                if (drone.inView) {
                    val dx = screenW * drone.screenXNorm - (displaySize.dp / 2)
                    val dy = screenH * drone.screenYNorm - (displaySize.dp / 2)
                    val isAimed = state.aimedDroneId == drone.id
                    Column(
                        modifier = Modifier
                            .offset(x = dx, y = dy)
                            .testTag("drone_${drone.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (drone.isBoss) {
                            Text(
                                text = drone.bossNameAr.ifBlank { "درون الزعيم" },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyberAmber,
                                modifier = Modifier
                                    .background(VoidBg.copy(alpha = 0.82f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        } else {
                            Text(
                                text = drone.droneClass.labelAr,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(drone.droneClass.accentColorHex),
                                modifier = Modifier
                                    .background(VoidBg.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                        if (drone.shieldHp > 0 && drone.maxShieldHp > 0) {
                            LinearProgressIndicator(
                                progress = { (drone.shieldHp.toFloat() / drone.maxShieldHp.toFloat()).coerceIn(0f, 1f) },
                                color = Color(0xFF00F5D4),
                                trackColor = VoidBg.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .width((displaySize * 0.7f).dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                        }
                        LinearProgressIndicator(
                            progress = { (drone.hp.toFloat() / drone.maxHp.toFloat()).coerceIn(0f, 1f) },
                            color = if (drone.isBoss) CyberAmber else if (isAimed) Color(0xFFFF3B30) else Color(drone.droneClass.accentColorHex),
                            trackColor = VoidBg.copy(alpha = 0.7f),
                            modifier = Modifier
                                .width((displaySize * 0.7f).dp)
                                .height(if (drone.isBoss) 6.dp else 4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Drone3DView(
                            drone = drone,
                            isStunned = now < drone.stunnedUntilMs,
                            isHitFlash = now < drone.hitFlashUntilMs,
                            isAttacking = now < drone.attackingUntilMs,
                            isDodging = now < drone.dodgingUntilMs,
                            isWallFlash = now < drone.hitWallFlashUntilMs,
                            isAimedAt = isAimed,
                            roomYaw = state.roomYaw,
                            roomPitch = state.roomPitch,
                            modifier = Modifier.size(displaySize.dp)
                        )
                    }
                } else {
                    // مؤشر اتجاه AR واضح على حافة الشاشة مع المسافة التقريبية لملاحقة الدرون فوراً بتحريك الجهاز
                    val onRight = drone.screenXNorm >= 0.5f
                    val edgeX = if (onRight) 0.94f else 0.06f
                    val edgeY = drone.screenYNorm.coerceIn(0.20f, 0.78f)
                    val distMeters = String.format(java.util.Locale.US, "%.1fم", (1.8f + (1.15f - drone.zDepth) * 4.5f).coerceIn(1.5f, 7.0f))
                    val accent = if (drone.isBoss) CyberAmber else NeonMagenta
                    Row(
                        modifier = Modifier
                            .offset(
                                x = (screenW * edgeX - if (onRight) 56.dp else 18.dp).coerceIn(8.dp, screenW - 84.dp),
                                y = screenH * edgeY - 18.dp
                            )
                            .background(VoidBg.copy(alpha = 0.84f), RoundedCornerShape(50))
                            .border(1.8.dp, accent, RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!onRight) {
                            Text("◀", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Black)
                        }
                        Text(
                            text = distMeters,
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (onRight) {
                            Text("▶", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

        // رسم حطام الدرونات المدمرة أثناء سقوطها بالجاذبية نحو أرضية الغرفة
        state.activeWrecks.forEach { wreck ->
            if (!wreck.inView) return@forEach
            val baseSize = if (wreck.isBoss) 142f else 90f
            val displaySize = (baseSize * wreck.screenScale).coerceIn(40f, 180f)
            DroneWreckView(
                wreck = wreck,
                modifier = Modifier
                    .offset(
                        x = screenW * wreck.screenXNorm - (displaySize.dp / 2),
                        y = screenH * wreck.screenYNorm - (displaySize.dp / 2)
                    )
                    .size(displaySize.dp)
            )
        }

        // إسقاطات PATCH وL-Bucks ثلاثية الأبعاد داخل الغرفة (قابلة للّمس أو التصويب!)
        state.soloDrops.forEach { drop ->
            if (!drop.inView) return@forEach
            RoomDropBadge(
                drop = drop,
                onCollect = { onCollectDrop(drop.id) },
                modifier = Modifier.offset(
                    x = (screenW * drop.screenXNorm - 42.dp).coerceIn(8.dp, screenW - 96.dp),
                    y = (screenH * drop.screenYNorm - 20.dp).coerceIn(70.dp, screenH - 120.dp)
                )
            )
        }

        // الدرون الحليف الذهبي (عند اختيار ميزة نواة الزعيم)
        if (state.helperDroneActive && state.helperDroneInView) {
            Column(
                modifier = Modifier.offset(
                    x = (screenW * state.helperDroneScreenX - 30.dp).coerceIn(10.dp, screenW - 76.dp),
                    y = (screenH * state.helperDroneScreenY - 30.dp).coerceIn(72.dp, screenH - 140.dp)
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "حليف",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberAmber,
                    modifier = Modifier
                        .background(VoidBg.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
                CompanionDrone3DView(modifier = Modifier.size(56.dp))
            }
        }

        // طبقة الرصاص الفيزيائي، الانفجارات، ونقطة التصويب المركزية الدقيقة
        BallisticBattleOverlay(
            bullets = state.activeBullets,
            impacts = state.activeImpacts,
            heat = state.heat,
            isOverheated = state.isOverheated,
            isReloading = state.isReloading,
            reloadProgress = state.reloadProgress,
            hitMarkerAlpha = state.hitMarkerAlpha,
            hitMarkerIsKill = state.hitMarkerIsKill,
            isLockedOn = isAimedAtTarget,
            floatingTexts = state.floatingTexts
        )

        // مسكة السلاح من منظور الشخص الأول (Light Wars AR) مع جميع الملحقات المركّبة والليزر الحي
        BlasterWeaponView(
            weapon = equipped,
            muzzleFlashAlpha = state.muzzleFlashAlpha,
            customization = state.customization,
            firstPersonGrip = true,
            isAimedAtTarget = isAimedAtTarget,
            swayX = (state.roomYaw * 0.04f).coerceIn(-0.08f, 0.08f),
            swayY = (state.roomPitch * 0.04f).coerceIn(-0.08f, 0.08f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-weaponW * 0.22f), y = (18.dp + recoilOffsetY))
                .width(weaponW * 1.15f)
                .height(weaponH * 1.32f)
                .alpha(0.96f)
        )

        // الشريط العلوي
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier
                            .background(SurfaceCard.copy(alpha = 0.8f), CircleShape)
                            .testTag("solo_exit_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "خروج", tint = TextPrimary)
                    }
                    Surface(color = SurfaceCard.copy(alpha = 0.82f), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = if (state.soloOverchargeWave) "شحن فائق ${state.soloWave}/100"
                            else "الموجة ${state.soloWave}/${SoloBossCatalog.STANDARD_MAX_WAVE}",
                            fontWeight = FontWeight.Bold,
                            color = if (activeBoss != null) NeonMagenta else if (state.soloOverchargeWave) CyberAmber else NeonCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = onRecenter,
                        modifier = Modifier
                            .background(SurfaceCard.copy(alpha = 0.82f), CircleShape)
                            .border(1.dp, NeonCyan.copy(alpha = 0.55f), CircleShape)
                            .testTag("solo_recenter_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "إعادة توسيط", tint = NeonCyan)
                    }
                }
                Surface(color = SurfaceCard.copy(alpha = 0.85f), shape = RoundedCornerShape(14.dp)) {
                    Text(
                        text = formatMatchClock(state.soloTimeRemainingSec),
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = if (state.soloTimeRemainingSec <= 15) NeonMagenta else TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = SurfaceCard.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFC83D).copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("solo_lbucks_badge")
                    ) {
                        Text(
                            text = "${state.lBucks} L-Bucks",
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFC83D),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                    Surface(color = SurfaceCard.copy(alpha = 0.85f), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "${state.soloScore} نقطة",
                            fontWeight = FontWeight.Bold,
                            color = CyberAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            RoomRadar360Strip(
                drones = state.soloDrones,
                drops = state.soloDrops,
                roomYaw = state.roomYaw,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(if (isTablet) 0.54f else 0.78f)
            )
            if (activeBoss != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoidBg.copy(alpha = 0.76f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "زعيم #${activeBoss.bossIndex.coerceAtLeast(1)}: ${activeBoss.bossNameAr.ifBlank { "درون الزعيم" }}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CyberAmber
                        )
                        Text(
                            text = "${activeBoss.hp}/${activeBoss.maxHp}",
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 11.sp,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    if (activeBoss.shieldHp > 0 && activeBoss.maxShieldHp > 0) {
                        LinearProgressIndicator(
                            progress = { (activeBoss.shieldHp.toFloat() / activeBoss.maxShieldHp.toFloat()).coerceIn(0f, 1f) },
                            color = Color(0xFF00F5D4),
                            trackColor = VoidBg.copy(alpha = 0.78f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    LinearProgressIndicator(
                        progress = { (activeBoss.hp.toFloat() / activeBoss.maxHp).coerceIn(0f, 1f) },
                        color = NeonMagenta,
                        trackColor = VoidBg.copy(alpha = 0.78f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            state.killFeed.take(2).forEach { entry ->
                Text(
                    text = entry.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(entry.colorHex),
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .background(VoidBg.copy(alpha = 0.62f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        // عناصر التحكم السفلية: صحة + أدوات تكتيكية | مخزن الرصاص + تلقيم + إطلاق
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    modifier = Modifier
                        .width(if (isTablet) 220.dp else 166.dp)
                        .background(VoidBg.copy(alpha = 0.76f), RoundedCornerShape(12.dp))
                        .padding(if (isTablet) 10.dp else 8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "درع الواجهة",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF)
                        )
                        Text(
                            text = "${state.visorShield}/${state.visorShieldMax}",
                            fontFamily = ChakraPetchFontFamily,
                            fontSize = 11.sp,
                            color = Color(0xFF00E5FF)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { (state.visorShield.toFloat() / state.visorShieldMax.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = Color(0xFF00E5FF),
                        trackColor = SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .testTag("solo_visor_shield_bar")
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "الصحة ${state.soloHp}/${state.soloMaxHp}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.soloHp < 70) NeonMagenta else CyberGreen
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { (state.soloHp.toFloat() / state.soloMaxHp).coerceIn(0f, 1f) },
                        color = if (state.soloHp < 70) NeonMagenta else CyberGreen,
                        trackColor = SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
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
                // عداد الرصاص وزر إعادة التلقيم
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = VoidBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, if (state.ammoInMag == 0) NeonMagenta else Color(0xFFFFD166).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${state.ammoInMag}/${equipped.magazineSize}",
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (state.ammoInMag == 0) NeonMagenta else Color(0xFFFFD166)
                            )
                            Text(
                                text = equipped.fireMode.labelAr,
                                fontSize = 9.sp,
                                color = TextPrimary
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(reloadSize)
                            .clip(ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp))
                            .clickable(enabled = !state.isReloading && state.ammoInMag < equipped.magazineSize, onClick = onReload)
                            .testTag("solo_reload_button"),
                        color = SurfaceCard.copy(alpha = 0.90f),
                        shape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.2.dp,
                            if (state.ammoInMag < equipped.magazineSize) TungstenGold.copy(alpha = 0.78f) else BroadcastWhite.copy(alpha = 0.2f)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "تلقيم",
                                tint = if (state.ammoInMag < equipped.magazineSize) TungstenGold else TextPrimary.copy(alpha = 0.35f),
                                modifier = Modifier.size(if (isTablet) 28.dp else 24.dp)
                            )
                        }
                    }
                }

                // زر الإطلاق (يدعم الضغط المستمر للأسلحة الآلية) بتصميم مشطوف احترافي
                val fireShape = ChamferedRectShape(
                    topStartCut = 18.dp,
                    topEndCut = 18.dp,
                    bottomEndCut = 18.dp,
                    bottomStartCut = 18.dp
                )
                Box(
                    modifier = Modifier
                        .size(fireSize)
                        .clip(fireShape)
                        .background(
                            when {
                                state.isOverheated || state.isReloading -> SurfaceCard
                                isAimedAtTarget -> SignalRed.copy(alpha = 0.96f)
                                else -> SignalRed.copy(alpha = 0.88f)
                            }
                        )
                        .border(
                            width = 2.dp,
                            color = when {
                                state.isOverheated || state.isReloading -> SignalRed.copy(alpha = 0.45f)
                                isAimedAtTarget -> BroadcastWhite
                                else -> BroadcastWhite.copy(alpha = 0.72f)
                            },
                            shape = fireShape
                        )
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isFireHeld = true
                                onFire()
                                waitForUpOrCancellation()
                                isFireHeld = false
                            }
                        }
                        .testTag("solo_fire_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.GpsFixed,
                            contentDescription = "إطلاق",
                            tint = if (state.isOverheated || state.isReloading) SignalRed else BroadcastWhite,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = when {
                                state.isReloading -> "تلقيم"
                                state.isOverheated -> "سخونة!"
                                else -> "إطلاق"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (state.isOverheated || state.isReloading) SignalRed else BroadcastWhite
                        )
                    }
                }
            }
        }

        if (state.pendingBossCoreChoices.isNotEmpty()) {
            BossCorePerkOverlay(
                choices = state.pendingBossCoreChoices,
                onSelect = onSelectBossCorePerk,
                modifier = Modifier.fillMaxSize()
            )
        }

        StatusOverlays(
            damageFlashAlpha = state.damageFlashAlpha,
            isFlashed = false,
            hasShield = state.visorShield > 0,
            beaconColor = null,
            countdownValue = state.countdownValue
        )
    }
}
