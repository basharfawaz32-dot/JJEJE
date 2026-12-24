package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem

/**
 * عارض مسكة السلاح ثلاثية الأبعاد بنظام اليد القتالية المصفّحة (OpenGL ES 2.0):
 * - نسخة مطابقة لهندسة Light Wars AR على الآيفون: جسم مشطوف بحواف معدنية PBR، شريحة مرتدّة،
 *   أيدي قتالية مصفّحة مع سوار مضيء، منظار زجاجي شفاف، ليزر توجيهي، وتعليقة متأرجحة.
 */
@Composable
fun FirstPersonBlasterView(
    weapon: BlasterLoadoutItem,
    customization: BlasterCustomization,
    muzzleFlashAlpha: Float = 0f,
    isAimedAtTarget: Boolean = false,
    isAds: Boolean = false,
    inspectProgress: Float = 0f,
    recoilKick: Float = 0f,
    swayX: Float = 0f,
    swayY: Float = 0f,
    isReloading: Boolean = false,
    lowPowerMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    FirstPerson3DBlasterView(
        weapon = weapon,
        customization = customization,
        muzzleFlashAlpha = muzzleFlashAlpha,
        isAds = isAds,
        inspectProgress = inspectProgress,
        recoilKick = recoilKick,
        swayX = swayX,
        swayY = swayY,
        isReloading = isReloading,
        lowPowerMode = lowPowerMode,
        modifier = modifier
    )
}
