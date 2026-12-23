package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BossCorePerk
import com.example.data.DroneTarget
import com.example.data.RoomDrop
import com.example.data.RoomDropType
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudInk
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TungstenGoldBright
import kotlin.math.PI

private fun wrapAngleRadar(rad: Float): Float {
    var a = rad % (2f * PI.toFloat())
    if (a > PI.toFloat()) a -= 2f * PI.toFloat()
    if (a < -PI.toFloat()) a += 2f * PI.toFloat()
    return a
}

/**
 * شريط رادار وبوصلة 360° أعلى شاشة القتال الفردي:
 * يُظهر أماكن جميع الدرونات وإسقاطات PATCH وL-Bucks حول الغرفة الكاملة
 * نسبةً إلى الاتجاه الحالي لكاميرا الجهاز (roomYaw).
 */
@Composable
fun RoomRadar360Strip(
    drones: List<DroneTarget>,
    drops: List<RoomDrop>,
    roomYaw: Float,
    modifier: Modifier = Modifier
) {
    val radarCyan = NeonCyan
    val bossGold = TungstenGoldBright
    Box(
        modifier = modifier
            .height(26.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(HudInk.copy(alpha = 0.72f))
            .border(1.dp, radarCyan.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
            .testTag("solo_radar_360")
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // خط الوسط يمثّل اتجاه الكاميرا الأمامي + حدود مجال الرؤية (FOV)
            drawLine(radarCyan.copy(alpha = 0.55f), Offset(cx, 2f), Offset(cx, h - 2f), strokeWidth = 2f)
            val fovHalf = (0.58f / PI.toFloat()) * (w * 0.5f)
            drawLine(radarCyan.copy(alpha = 0.25f), Offset(cx - fovHalf, 4f), Offset(cx - fovHalf, h - 4f), strokeWidth = 1.2f)
            drawLine(radarCyan.copy(alpha = 0.25f), Offset(cx + fovHalf, 4f), Offset(cx + fovHalf, h - 4f), strokeWidth = 1.2f)

            // إشارات الإسقاطات داخل الغرفة 360°
            drops.forEach { drop ->
                val rel = wrapAngleRadar(drop.worldX - roomYaw)
                val x = (cx + (rel / PI.toFloat()) * (w * 0.46f)).coerceIn(8f, w - 8f)
                val c = if (drop.type == RoomDropType.PATCH) Color(0xFF22C574) else Color(0xFFFFC83D)
                drawCircle(c, radius = 3.5f, center = Offset(x, cy + 5f))
            }

            // إشارات الدرونات حول 360°
            drones.forEach { d ->
                val rel = wrapAngleRadar(d.worldX - roomYaw)
                val x = (cx + (rel / PI.toFloat()) * (w * 0.46f)).coerceIn(8f, w - 8f)
                val c = if (d.isBoss) bossGold else Color(d.droneClass.accentColorHex)
                val r = if (d.isBoss) 5.5f else 4.0f
                drawCircle(c, radius = r, center = Offset(x, cy - 1f))
                if (d.isBoss) {
                    drawCircle(Color.White, radius = r + 1.5f, center = Offset(x, cy - 1f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .align(Alignment.Center),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("يسار 90°", fontSize = 8.sp, color = BroadcastWhite.copy(alpha = 0.50f))
            Text("أمام 360°", fontSize = 8.sp, color = NeonCyan.copy(alpha = 0.72f), fontWeight = FontWeight.Bold)
            Text("يمين 90°", fontSize = 8.sp, color = BroadcastWhite.copy(alpha = 0.50f))
        }
    }
}

/**
 * بطاقة إسقاط ثلاثي الأبعاد داخل الغرفة (PATCH للعلاج أو L-Bucks للعملة).
 * يمكن جمعها باللمس المباشر أو بالتصويب وإطلاق النار عليها.
 */
@Composable
fun RoomDropBadge(
    drop: RoomDrop,
    onCollect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPatch = drop.type == RoomDropType.PATCH
    val accent = Color(drop.type.colorHex)
    Surface(
        onClick = onCollect,
        color = HudInk.copy(alpha = 0.88f),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.8.dp, accent),
        modifier = modifier
            .testTag("room_drop_${drop.type.name.lowercase()}_${drop.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPatch) "+" else "L",
                    fontFamily = ChakraPetchFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = HudInk
                )
            }
            Column {
                Text(
                    text = drop.type.labelAr,
                    fontFamily = ChakraPetchFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = if (isPatch) "+${drop.amount} صحة" else "+${drop.amount}",
                    fontSize = 9.sp,
                    color = BroadcastWhite
                )
            }
        }
    }
}

/**
 * نافذة اختيار ميزة نواة الزعيم (Boss-Core Perk) بعد إسقاط أي زعيم في الموجات 5، 10، 15...
 */
@Composable
fun BossCorePerkOverlay(
    choices: List<BossCorePerk>,
    onSelect: (BossCorePerk) -> Unit,
    modifier: Modifier = Modifier
) {
    if (choices.isEmpty()) return
    Box(
        modifier = modifier
            .background(HudInk.copy(alpha = 0.82f))
            .testTag("boss_core_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(520.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(HudGlass.copy(alpha = 0.96f))
                .border(2.dp, TungstenGoldBright, RoundedCornerShape(18.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "نواة الزعيم جاهزة!",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TungstenGoldBright
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "اختر ترقية فورية لهذه الجولة",
                fontSize = 12.sp,
                color = BroadcastWhite.copy(alpha = 0.82f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                choices.forEach { perk ->
                    val accent = Color(perk.colorHex)
                    Surface(
                        color = HudInk.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, accent),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(perk) }
                            .testTag("boss_perk_${perk.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(accent, CircleShape)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = perk.titleAr,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = perk.descAr,
                                fontSize = 10.sp,
                                color = BroadcastWhite.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
