package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import com.example.BuildConfig
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.ui.components.APP_BRAND_NAME_AR
import com.example.ui.components.DeveloperCreditBadge
import com.example.ui.components.LaserPulseLogo
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.OfficialGoogleSignInButton
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalStatBadge
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.AlexandriaFontFamily
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg

@Composable
fun SettingsScreen(
    state: GameUiState,
    onSaveName: (String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onToggleGyro: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit = {},
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onResetStats: () -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var nameInput by remember(state.playerName) { mutableStateOf(state.playerName) }

    TacticalMenuFrame(
        currentScreen = GameScreen.SETTINGS,
        state = state,
        onNavigate = onNavigate
    ) { isTablet ->
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(title = "الإعدادات", onBack = onBack)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 24.dp else 18.dp, vertical = if (isTablet) 12.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTablet) 22.dp else 16.dp)
            ) {
                // عمود ملف اللاعب والإحصائيات
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isTablet) 16.dp else 10.dp)
                ) {
                    // بطاقة الحساب (قوقل أو ضيف مع خيار حفظ التقدم في أي وقت)
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("settings_account_card"),
                        borderColor = if (state.isGoogleSignedIn) CyberGreen.copy(alpha = 0.7f) else CyberAmber.copy(alpha = 0.7f)
                    ) {
                        Column(
                            modifier = Modifier.padding(if (isTablet) 16.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TacticalSectionHeader(
                                title = if (state.isGoogleSignedIn) "حساب قوقل مرتبط" else "حساب ضيف",
                                subtitle = if (state.isGoogleSignedIn) {
                                    state.authEmail ?: "تقدمك محفوظ ومتزامن مع السيرفر"
                                } else {
                                    "تصفّح المتصدرين والعب محلياً — واربط قوقل لحفظ التقدم وإضافة الأصدقاء"
                                },
                                accent = if (state.isGoogleSignedIn) CyberGreen else CyberAmber
                            )
                            if (state.isGoogleSignedIn) {
                                NeonActionButton(
                                    text = "تسجيل الخروج من قوقل",
                                    accentColor = NeonMagenta,
                                    icon = Icons.Default.Logout,
                                    testTag = "settings_google_sign_out",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onGoogleSignOut
                                )
                            } else {
                                OfficialGoogleSignInButton(
                                    text = "حفظ التقدم وربط قوقل",
                                    isLoading = state.authLoading,
                                    testTag = "settings_google_sign_in",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = onGoogleSignIn
                                )
                            }
                        }
                    }

                    NeonGlassCard(borderColor = NeonCyan.copy(alpha = 0.6f)) {
                        Column(modifier = Modifier.padding(if (isTablet) 18.dp else 14.dp)) {
                            TacticalSectionHeader(
                                title = "اسم اللاعب",
                                subtitle = "يظهر لأصدقائك داخل الغرف المحلية والمتصدرين",
                                accent = NeonCyan
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it.take(16) },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = NeonCyan) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = SurfaceBorder,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("player_name_input")
                                )
                                NeonActionButton(
                                    text = "حفظ",
                                    accentColor = NeonCyan,
                                    testTag = "save_name_button",
                                    onClick = { onSaveName(nameInput) }
                                )
                            }
                        }
                    }

                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = CyberAmber.copy(alpha = 0.58f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isTablet) 18.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TacticalSectionHeader(
                                    title = "ملخص الإنجازات",
                                    accent = CyberAmber
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TacticalStatBadge("الترتيب", "#${state.rank}", CyberAmber, Modifier.weight(1f))
                                    TacticalStatBadge("المستوى", "${state.level}", NeonCyan, Modifier.weight(1f))
                                    TacticalStatBadge("الخبرة", "${state.xp}", CyberGreen, Modifier.weight(1f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TacticalStatBadge("الفوز", "${state.totalWins}", CyberAmber, Modifier.weight(1f))
                                    TacticalStatBadge("الإقصاءات", "${state.totalEliminations}", NeonMagenta, Modifier.weight(1f))
                                }
                            }
                            NeonActionButton(
                                text = "تصفير الترتيب والإحصائيات",
                                accentColor = NeonMagenta,
                                icon = Icons.Default.DeleteOutline,
                                testTag = "reset_stats_button",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onResetStats
                            )
                        }
                    }

                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("settings_version_card"),
                        borderColor = CyberGreen.copy(alpha = 0.65f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(if (isTablet) 16.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LaserPulseLogo(size = 46.dp, borderColor = CyberGreen)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = APP_BRAND_NAME_AR,
                                        fontFamily = AlexandriaFontFamily,
                                        fontSize = 16.sp,
                                        lineHeight = 23.sp,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary,
                                        letterSpacing = 0.sp,
                                        maxLines = 1
                                    )
                                    DeveloperCreditBadge(compact = true)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TacticalStatBadge("الإصدار", "v${BuildConfig.VERSION_NAME}", CyberGreen, Modifier.weight(1f))
                                TacticalStatBadge("رقم البناء", "#${BuildConfig.VERSION_CODE}", NeonCyan, Modifier.weight(1f))
                            }
                            Text(
                                text = "يمكن تثبيت هذا الملف مباشرة فوق الإصدار القديم مع الاحتفاظ الكامل بالتقدم والأسلحة والإحصائيات.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // عمود مفاتيح الصوت والاهتزاز والكاميرا والجيروسكوب
                NeonGlassCard(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .padding(bottom = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = if (isTablet) 22.dp else 14.dp, vertical = if (isTablet) 18.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isTablet) 18.dp else 10.dp)
                    ) {
                        TacticalSectionHeader(
                            title = "تفضيلات اللعب والصوت",
                            subtitle = "مخصصة للعب السلس على الأجهزة اللوحية والهواتف",
                            accent = CyberGreen
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TacticalStatBadge(
                                label = "وضع التتبع المكتشف",
                                value = state.trackingModeBadgeAr,
                                accent = CyberAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalStatBadge(
                                label = "تأكيد الإصابة في الغرفة",
                                value = state.hitConfirmChannelAr,
                                accent = if (state.hasRearFlash) CyberGreen else NeonCyan,
                                modifier = Modifier.weight(1.2f).testTag("settings_hit_confirm_channel")
                            )
                        }
                        SettingToggleRow(
                            title = "وضع الأداء للأجهزة الضعيفة",
                            subtitle = if (state.isLowEndDevice) {
                                "تم اكتشاف جهاز بموارد محدودة وتفعيله تلقائياً لمنع التعليق"
                            } else {
                                "يخفف تحليل الكاميرا وعدد المؤثرات لضمان سلاسة اللعب"
                            },
                            icon = Icons.Default.Speed,
                            checked = state.lowPowerMode,
                            isTablet = isTablet,
                            testTag = "toggle_low_power_mode",
                            onCheckedChange = onToggleLowPowerMode
                        )
                        SettingToggleRow(
                            title = "الوضع الداكن",
                            subtitle = if (state.darkModeEnabled) "واجهة قتالية داكنة مريحة للعين في الإضاءة المنخفضة" else "واجهة بث صناعية مشرقة — فعّل للوضع الداكن",
                            icon = if (state.darkModeEnabled) Icons.Default.DarkMode else Icons.Default.LightMode,
                            checked = state.darkModeEnabled,
                            isTablet = isTablet,
                            testTag = "toggle_dark_mode",
                            onCheckedChange = onToggleDarkMode
                        )
                        SettingToggleRow(
                            title = "المؤثرات الصوتية",
                            subtitle = "أصوات الرصاص والتلقيم والانفجارات والقنبلة الصاعقة",
                            icon = Icons.Default.VolumeUp,
                            checked = state.soundEnabled,
                            isTablet = isTablet,
                            testTag = "toggle_sound",
                            onCheckedChange = onToggleSound
                        )
                        SettingToggleRow(
                            title = "الاهتزاز",
                            subtitle = "اهتزاز تفاعلي عند الإطلاق والإصابة",
                            icon = Icons.Default.Vibration,
                            checked = state.hapticsEnabled,
                            isTablet = isTablet,
                            testTag = "toggle_haptics",
                            onCheckedChange = onToggleHaptics
                        )
                        SettingToggleRow(
                            title = "الكاميرا المباشرة",
                            subtitle = "أطفئها لاستخدام خلفية الساحة الرقمية",
                            icon = Icons.Default.CameraAlt,
                            checked = state.cameraEnabled,
                            isTablet = isTablet,
                            testTag = "toggle_camera",
                            onCheckedChange = onToggleCamera
                        )
                        SettingToggleRow(
                            title = "التصويب بالجيروسكوب",
                            subtitle = "تحريك الكاميرا لتوجيه النقطة بحركة الجهاز",
                            icon = Icons.Default.ScreenRotation,
                            checked = state.gyroAimEnabled,
                            isTablet = isTablet,
                            testTag = "toggle_gyro",
                            onCheckedChange = onToggleGyro
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    isTablet: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (isTablet) 42.dp else 36.dp)
                .background((if (checked) NeonCyan else SurfaceBorder).copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = if (checked) NeonCyan else TextSecondary,
                modifier = Modifier.size(if (isTablet) 22.dp else 19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(subtitle, fontSize = if (isTablet) 12.sp else 11.sp, color = TextSecondary, maxLines = 1)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(checkedThumbColor = VoidBg, checkedTrackColor = NeonCyan)
        )
    }
}
