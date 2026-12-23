package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlasterLoadoutItem
import com.example.ui.theme.StudioWeaponPad

/**
 * كتالوج الصور ثلاثية الأبعاد عالية الدقة لجميع أسلحة الموسم الأول الـ 23.
 * يوحّد اتجاه الفوهة (يميناً) لكل سلاح حتى يظهر العرض متناسقاً في الترسانة والشاشة الرئيسية.
 */
object BlasterArtCatalog {

    @DrawableRes
    fun drawableResFor(blasterId: String): Int = when (blasterId) {
        "viper" -> R.drawable.blaster_viper
        "onyx" -> R.drawable.blaster_onyx
        "piranha" -> R.drawable.blaster_piranha
        "volt" -> R.drawable.blaster_volt
        "condor" -> R.drawable.blaster_condor
        "hornet" -> R.drawable.blaster_hornet
        "mongoose" -> R.drawable.blaster_mongoose
        "locust" -> R.drawable.blaster_locust
        "mantis" -> R.drawable.blaster_mantis
        "gepard" -> R.drawable.blaster_gepard
        "stingray" -> R.drawable.blaster_stingray
        "rattler" -> R.drawable.blaster_rattler
        "kodiak" -> R.drawable.blaster_kodiak
        "osprey" -> R.drawable.blaster_osprey
        "bison" -> R.drawable.blaster_bison
        "caracal" -> R.drawable.blaster_caracal
        "longbow" -> R.drawable.blaster_longbow
        "kestrel" -> R.drawable.blaster_kestrel
        "squall" -> R.drawable.blaster_squall
        "breaker" -> R.drawable.blaster_breaker
        "warthog" -> R.drawable.blaster_warthog
        "mammoth" -> R.drawable.blaster_mammoth
        "havoc" -> R.drawable.blaster_havoc
        else -> R.drawable.blaster_viper
    }

    /**
     * الأسلحة التي جاءت مصوّرة باتجاه اليسار تُقلب أفقياً لتتجه جميعاً نحو اليمين.
     */
    private val flipHorizontalIds = setOf(
        "viper", "onyx", "mantis", "kodiak", "bison", "squall", "warthog"
    )

    fun shouldFlipHorizontal(blasterId: String): Boolean = blasterId in flipHorizontalIds
}

/**
 * عارض صورة السلاح عالية الدقة داخل منصة الاستوديو المتناسقة مع خلفية الريندر (#E8E4DC).
 */
@Composable
fun BlasterStudioImage(
    blaster: BlasterLoadoutItem,
    modifier: Modifier = Modifier,
    padding: Dp = 6.dp,
    fillBackground: Boolean = true,
    contentScale: ContentScale = ContentScale.Fit,
    isLocked: Boolean = false
) {
    val flip = BlasterArtCatalog.shouldFlipHorizontal(blaster.id)
    Box(
        modifier = modifier.then(
            if (fillBackground) Modifier.background(StudioWeaponPad) else Modifier
        ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = BlasterArtCatalog.drawableResFor(blaster.id)),
            contentDescription = blaster.nameAr,
            contentScale = contentScale,
            colorFilter = if (isLocked) {
                ColorFilter.tint(Color(0xFF4B505A).copy(alpha = 0.58f), BlendMode.SrcAtop)
            } else null,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .graphicsLayer {
                    scaleX = if (flip) -1f else 1f
                    alpha = if (isLocked) 0.52f else 1f
                }
        )
    }
}
