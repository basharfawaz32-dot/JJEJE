package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem

/**
 * عارض الأسلحة ثلاثي الأبعاد الموحّد (OpenGL ES 2.0 PBR) لجميع أسلحة نبض الليزر الـ 23.
 * يدعم وضع المسكة الأولى داخل المعركة (firstPersonGrip = true) ووضع الاستوديو الدوّار (false).
 */
@Composable
fun BlasterWeaponView(
    weapon: BlasterLoadoutItem,
    muzzleFlashAlpha: Float = 0f,
    customization: BlasterCustomization? = null,
    firstPersonGrip: Boolean = false,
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
    val resolvedCustom = customization ?: BlasterCustomization()
    if (firstPersonGrip) {
        FirstPersonBlasterView(
            weapon = weapon,
            customization = resolvedCustom,
            muzzleFlashAlpha = muzzleFlashAlpha,
            isAimedAtTarget = isAimedAtTarget,
            isAds = isAds,
            inspectProgress = inspectProgress,
            recoilKick = recoilKick,
            swayX = swayX,
            swayY = swayY,
            isReloading = isReloading,
            lowPowerMode = lowPowerMode,
            modifier = modifier
        )
    } else {
        Gunsmith3DPreview(
            weapon = weapon,
            customization = resolvedCustom,
            autoSpin = true,
            interactive = false,
            lowPowerMode = lowPowerMode,
            modifier = modifier
        )
    }
}
