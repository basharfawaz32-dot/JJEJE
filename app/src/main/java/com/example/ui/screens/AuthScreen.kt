package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.GameUiState
import com.example.ui.components.APP_BRAND_NAME_AR
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.DeveloperCreditBadge
import com.example.ui.components.LaserPulseLogo
import com.example.ui.components.NeonActionButton
import com.example.ui.components.OfficialGoogleSignInButton
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.AlexandriaFontFamily
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright
import com.example.ui.theme.isLightWarsDarkTheme

/**
 * شاشة الترحيب وتسجيل الدخول (أول تشغيل أو عند التحديث للنسخة 3.0.0):
 * - تسجيل الدخول بحساب قوقل (بشعار قوقل الرسمي رباعي الألوان) لحفظ التقدم وإضافة الأصدقاء.
 * - أو الدخول كضيف مع اختيار الاسم بحرية، مع إمكانية مشاهدة المتصدرين واللعب المحلي الكامل والترقية لقوقل لاحقاً في أي وقت.
 */
@Composable
fun AuthScreen(
    state: GameUiState,
    onGoogleSignIn: () -> Unit,
    onContinueAsGuest: (String) -> Unit
) {
    val isDark = isLightWarsDarkTheme
    var guestName by remember(state.playerName) {
        mutableStateOf(state.playerName.ifBlank { "" })
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
    ) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)

        Image(
            painter = painterResource(id = if (isDark) R.drawable.img_arena_bg else R.drawable.img_studio_lobby_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isDark) 0.45f else 0.60f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to StudioBg.copy(alpha = 0.90f),
                        0.55f to StudioBg.copy(alpha = 0.72f),
                        1.0f to StudioBg.copy(alpha = 0.92f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (isTablet) 42.dp else 18.dp, vertical = if (isTablet) 24.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 32.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // الجانب الأيمن: هوية نبض الليزر + مميزات النسخة الجديدة + اسم المطور
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    LaserPulseLogo(size = if (isTablet) 78.dp else 56.dp, borderColor = BroadcastRed)
                    Column {
                        Text(
                            text = APP_BRAND_NAME_AR,
                            fontFamily = AlexandriaFontFamily,
                            fontSize = if (isTablet) 36.sp else 26.sp,
                            lineHeight = if (isTablet) 44.sp else 33.sp,
                            fontWeight = FontWeight.Black,
                            color = StudioInk,
                            letterSpacing = 0.sp,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BroadcastTagPill(
                                text = "الإصدار الرسمي",
                                backgroundColor = BroadcastRed,
                                contentColor = BroadcastWhite
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = BarlowCondensedFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = StudioMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isTablet) 22.dp else 12.dp))

                Text(
                    text = "احفظ تقدمك وأضف أصدقاءك أو ابدأ كضيف فوراً",
                    fontSize = if (isTablet) 19.sp else 15.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "اللعب داخل الغرفة يبقى 100% محلياً عبر الواي فاي ونقطة الاتصال بدون إنترنت — السحابة مخصصة فقط لحفظ الحساب وقائمة المتصدرين والأصدقاء.",
                    fontSize = if (isTablet) 13.sp else 11.sp,
                    color = StudioMuted,
                    lineHeight = if (isTablet) 20.sp else 16.sp
                )

                Spacer(modifier = Modifier.height(if (isTablet) 18.dp else 10.dp))

                AuthFeatureLine(Icons.Default.WifiTethering, "مباريات محلية حتى 8 لاعبين + طور 2 ضد 2 و3 ضد 3", TacticalGreen)
                AuthFeatureLine(Icons.Default.Leaderboard, "قائمة متصدرين حقيقية متاحة للضيوف أيضاً", TungstenGold)
                AuthFeatureLine(Icons.Default.Group, "إضافة الأصدقاء بكود خاص (يتطلب حساب قوقل)", AlphaBlue)
                AuthFeatureLine(Icons.Default.CloudDone, "اربط حساب الضيف بقوقل لاحقاً في أي وقت دون خسارة تقدمك", BroadcastRed)

                Spacer(modifier = Modifier.height(if (isTablet) 22.dp else 12.dp))
                DeveloperCreditBadge(compact = false)
            }

            // الجانب الأيسر: بطاقة تسجيل الدخول بحساب قوقل أو كضيف
            val cardShape = ChamferedRectShape(topEndCut = 20.dp, bottomStartCut = 20.dp)
            Column(
                modifier = Modifier
                    .weight(0.52f)
                    .background(StudioSurface.copy(alpha = 0.96f), cardShape)
                    .border(2.dp, StudioInk, cardShape)
                    .verticalScroll(rememberScrollState())
                    .padding(if (isTablet) 28.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTablet) 14.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "اختر طريقة الدخول",
                    fontSize = if (isTablet) 20.sp else 16.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk
                )

                OfficialGoogleSignInButton(
                    text = "تسجيل الدخول عبر قوقل",
                    isLoading = state.authLoading,
                    testTag = "auth_google_button",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onGoogleSignIn
                )

                Text(
                    text = "موصى به: يحفظ مستواك وأسلحتك ويفعّل إضافة الأصدقاء والمنافسة في المتصدرين.",
                    fontSize = 11.sp,
                    color = StudioMuted,
                    textAlign = TextAlign.Center
                )

                if (!state.authErrorMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BroadcastRed.copy(alpha = 0.14f), ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                            .border(1.dp, BroadcastRed, ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = state.authErrorMessage,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BroadcastRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = StudioBorder)
                    Text("أو", fontSize = 12.sp, fontWeight = FontWeight.Black, color = StudioMuted)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = StudioBorder)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "الدخول كضيف (تختار اسمك الآن وتقدر تربط قوقل لاحقاً)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioInk
                    )
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it.take(16) },
                        singleLine = true,
                        label = { Text("اسم الحساب كضيف") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = AlphaBlue) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AlphaBlue,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = StudioInk,
                            unfocusedTextColor = StudioInk
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_guest_name_input")
                    )
                    NeonActionButton(
                        text = "المتابعة كضيف",
                        accentColor = HudInk,
                        icon = Icons.Default.PlayArrow,
                        testTag = "auth_guest_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onContinueAsGuest(guestName) }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioPanel, ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "بصفتك ضيفاً يمكنك اللعب ومشاهدة المتصدرين بحرية — فقط إضافة الأصدقاء وحفظ التقدم يتطلبان قوقل.",
                        fontSize = 10.sp,
                        color = StudioMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureLine(icon: ImageVector, text: String, tint: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = StudioInk
        )
    }
}
