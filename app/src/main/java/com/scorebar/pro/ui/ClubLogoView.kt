package com.scorebar.pro.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.scorebar.pro.data.LogoCache

@Composable
fun ClubLogoImage(
    logoUrl: String,
    code: String,
    primaryColor: Int,
    secondaryColor: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(logoUrl, code) {
        mutableStateOf<Bitmap?>(
            LogoCache.getMemoryCached(logoUrl)
                ?: LogoCache.createShieldFallback(code, primaryColor, secondaryColor)
        )
    }

    LaunchedEffect(logoUrl, code) {
        bitmap = LogoCache.loadLogo(logoUrl, code, primaryColor, secondaryColor)
    }

    bitmap?.let { bmp ->
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = code,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    }
}
