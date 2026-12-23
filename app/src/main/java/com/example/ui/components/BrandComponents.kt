package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.TungstenGoldBright

const val DEVELOPER_CREDIT_AR = "بشار فواز الهذلي"
const val APP_BRAND_NAME_AR = "نبض الليزر"

/**
 * شعار اللعبة الموحّد «نبض الليزر» المدمج داخل الواجهات من ملف الأيقونة الجديدة.
 */
@Composable
fun LaserPulseLogo(
    size: Dp = 44.dp,
    borderColor: Color = BroadcastRed,
    modifier: Modifier = Modifier
) {
    val shape = ChamferedRectShape(topEndCut = (size * 0.22f), bottomStartCut = (size * 0.22f))
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF101318))
            .border(1.6.dp, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_pulse_logo),
            contentDescription = APP_BRAND_NAME_AR,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * شعار قوقل الرسمي رباعي الألوان (الأحمر والأصفر والأخضر والأزرق) — بدون حرف G أزرق مسطح!
 */
@Composable
fun GoogleLogoIcon(
    size: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.19f
        val pad = strokeW * 0.56f
        val arcSize = Size(w - pad * 2f, h - pad * 2f)
        val topLeft = Offset(pad, pad)

        // Google Blue arc (right/bottom-right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -14f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW)
        )
        // Google Green arc (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW)
        )
        // Google Yellow arc (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW)
        )
        // Google Red arc (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 218f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW)
        )
        // Google Blue horizontal crossbar
        val barTop = h * 0.42f
        val barBottom = h * 0.585f
        val barPath = Path().apply {
            moveTo(w * 0.51f, barTop)
            lineTo(w * 0.94f, barTop)
            lineTo(w * 0.94f, barBottom)
            lineTo(w * 0.51f, barBottom)
            close()
        }
        drawPath(barPath, color = Color(0xFF4285F4))
    }
}

/**
 * زر تسجيل الدخول الرسمي عبر قوقل بخلفية بيضاء نظيفة وشعار قوقل الأصلي رباعي الألوان.
 */
@Composable
fun OfficialGoogleSignInButton(
    text: String = "تسجيل الدخول بحساب قوقل",
    isLoading: Boolean = false,
    testTag: String = "google_sign_in_button",
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !isLoading, onClick = onClick)
            .testTag(testTag),
        color = Color.White,
        border = BorderStroke(1.4.dp, Color(0xFFDADCE0)),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = Color(0xFF4285F4)
                )
            } else {
                GoogleLogoIcon(size = 22.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (isLoading) "جاري التحقق من حساب قوقل..." else text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F),
                maxLines = 1
            )
        }
    }
}

/**
 * شارة اسم مطور اللعبة: بشار فواز الهذلي.
 */
@Composable
fun DeveloperCreditBadge(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp)
    Row(
        modifier = modifier
            .background(if (compact) StudioPanel else HudInk, shape)
            .border(1.dp, if (compact) BroadcastRed.copy(alpha = 0.55f) else TungstenGoldBright.copy(alpha = 0.65f), shape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("developer_credit_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Verified,
            contentDescription = null,
            tint = if (compact) BroadcastRed else TungstenGoldBright,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "تطوير: $DEVELOPER_CREDIT_AR",
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Black,
            color = if (compact) StudioInk else BroadcastWhite,
            maxLines = 1
        )
    }
}
