package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.OfficialGoogleSignInButton
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalMenuFrame
import com.example.ui.components.TacticalSectionHeader
import com.example.ui.components.TacticalStatBadge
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
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold

/**
 * شاشة الأصدقاء الحقيقية المرتبطة بالسيرفر:
 * - إضافة الأصدقاء تتطلب تسجيل دخول بحساب قوقل (الضيف تظهر له بطاقة أنيقة للترقية وحفظ تقدمه).
 * - تعرض كود الصديق الخاص بك (6 أحرف/أرقام) مع زر نسخ، وخانة إضافة صديق بالكود، وقائمة الأصدقاء المباشرة.
 */
@Composable
fun FriendsScreen(
    state: GameUiState,
    onGoogleSignIn: () -> Unit,
    onCopyCode: (String) -> Unit,
    onAddFriendByCode: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onNavigate: (GameScreen) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var codeInput by remember { mutableStateOf("") }

    TacticalMenuFrame(
        currentScreen = GameScreen.FRIENDS,
        state = state,
        onNavigate = onNavigate,
        backdropRes = R.drawable.img_armory_studio_bg
    ) { isTablet ->
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "الأصدقاء (${state.friends.size})",
                onBack = onBack
            )

            if (!state.isGoogleSignedIn) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val cardShape = ChamferedRectShape(topEndCut = 18.dp, bottomStartCut = 18.dp)
                    Column(
                        modifier = Modifier
                            .width(if (isTablet) 560.dp else 440.dp)
                            .background(StudioSurface, cardShape)
                            .border(2.dp, StudioInk, cardShape)
                            .padding(28.dp)
                            .testTag("friends_google_gate"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .background(AlphaBlue.copy(alpha = 0.16f), CircleShape)
                                .border(1.5.dp, AlphaBlue, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Group, contentDescription = null, tint = AlphaBlue, modifier = Modifier.size(32.dp))
                        }
                        Text(
                            text = "إضافة الأصدقاء تتطلب حساب قوقل",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = StudioInk,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "أنت تتصفح حالياً كضيف (${state.playerName}). يمكنك مشاهدة قائمة المتصدرين واللعب المحلي مجاناً، وعند ربط حسابك بقوقل يُحفظ تقدمك تلقائياً وتتمكن من إضافة الأصدقاء!",
                            fontSize = 12.sp,
                            color = StudioMuted,
                            textAlign = TextAlign.Center
                        )
                        OfficialGoogleSignInButton(
                            text = "ربط الحساب وحفظ التقدم بقوقل",
                            isLoading = state.authLoading,
                            testTag = "friends_upgrade_google_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onGoogleSignIn
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = if (isTablet) 24.dp else 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isTablet) 20.dp else 12.dp)
                ) {
                    // العمود الأيمن: كودك الخاص + إضافة صديق
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NeonGlassCard(
                            borderColor = TungstenGold,
                            backgroundColor = StudioSurface
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TacticalSectionHeader(
                                    title = "كود الصديق الخاص بك",
                                    subtitle = "شاركه مع أصدقائك ليضيفوك فوراً",
                                    accent = TungstenGold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(HudInk, ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = state.myFriendCode.ifBlank { "------" },
                                        fontFamily = BarlowCondensedFontFamily,
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Black,
                                        color = TungstenGold,
                                        letterSpacing = 3.sp,
                                        modifier = Modifier.testTag("my_friend_code_text")
                                    )
                                    IconButton(
                                        onClick = { if (state.myFriendCode.isNotBlank()) onCopyCode(state.myFriendCode) },
                                        modifier = Modifier.testTag("copy_friend_code_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ الكود", tint = BroadcastWhite)
                                    }
                                }
                            }
                        }

                        NeonGlassCard(
                            borderColor = AlphaBlue,
                            backgroundColor = StudioSurface
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TacticalSectionHeader(
                                    title = "إضافة صديق بالكود",
                                    subtitle = "أدخل الكود المكوّن من 6 أحرف/أرقام",
                                    accent = AlphaBlue
                                )
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { raw ->
                                        codeInput = raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
                                    },
                                    singleLine = true,
                                    label = { Text("مثال: A7K9P2") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AlphaBlue,
                                        unfocusedBorderColor = StudioBorder,
                                        focusedTextColor = StudioInk,
                                        unfocusedTextColor = StudioInk
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("friend_code_input")
                                )
                                NeonActionButton(
                                    text = "إضافة صديق",
                                    accentColor = AlphaBlue,
                                    icon = Icons.Default.PersonAdd,
                                    enabled = codeInput.length == 6,
                                    testTag = "add_friend_button",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        onAddFriendByCode(codeInput)
                                        codeInput = ""
                                    }
                                )
                            }
                        }
                    }

                    // العمود الأيسر: قائمة الأصدقاء المباشرة من Firestore
                    NeonGlassCard(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        borderColor = StudioInk,
                        backgroundColor = StudioSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TacticalSectionHeader(
                                title = "قائمة أصدقائك (${state.friends.size})",
                                subtitle = "مرتبطة بحساب قوقل — اللعب يبقى محلياً بالكامل",
                                accent = TacticalGreen
                            )

                            when {
                                state.friendsLoading -> Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = AlphaBlue)
                                }
                                state.friends.isEmpty() -> Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(StudioPanel, ChamferedRectShape(topEndCut = 12.dp, bottomStartCut = 12.dp))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "لا يوجد أصدقاء بعد.\nأضف صديقك عبر الكود أو من شاشة المتصدرين مباشرة!",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StudioMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                else -> LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.friends, key = { it.friendUid }) { friend ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(StudioPanel, ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                                                .border(1.2.dp, StudioBorder, ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp))
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = friend.displayName,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = StudioInk
                                                )
                                                Text(
                                                    text = "الكود: ${friend.friendCode} • المستوى ${friend.level}",
                                                    fontSize = 11.sp,
                                                    color = StudioMuted
                                                )
                                            }
                                            TacticalStatBadge("فوز", "${friend.wins}", TungstenGold)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            IconButton(
                                                onClick = { onRemoveFriend(friend.friendUid) },
                                                modifier = Modifier.testTag("remove_friend_${friend.friendUid}")
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف صديق", tint = BroadcastRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
