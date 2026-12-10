package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class DynamicAlbumPalette(
    val accent: Color = AppleCrimson,
    val secondaryAccent: Color = PixelIndigo,
    val ambientTop: Color = Color(0xFF3E1226),
    val ambientMid: Color = Color(0xFF1D1738),
    val ambientBottom: Color = ObsidianBackground,
    val onAccent: Color = Color.White
) {
    companion object {
        val Default = DynamicAlbumPalette()
    }
}

object AlbumPaletteExtractor {

    suspend fun extract(context: Context, artworkUri: Uri?): DynamicAlbumPalette {
        if (artworkUri == null) return DynamicAlbumPalette.Default
        return withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(160)
                    .build()

                val result = loader.execute(request) as? SuccessResult ?: return@withContext DynamicAlbumPalette.Default
                val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                    ?.copy(Bitmap.Config.ARGB_8888, false)
                    ?: return@withContext DynamicAlbumPalette.Default

                val palette = Palette.from(bitmap).generate()
                val vibrant = palette.vibrantSwatch?.rgb?.let { Color(it) }
                    ?: palette.lightVibrantSwatch?.rgb?.let { Color(it) }
                    ?: palette.dominantSwatch?.rgb?.let { Color(it) }
                    ?: AppleCrimson

                val muted = palette.darkVibrantSwatch?.rgb?.let { Color(it) }
                    ?: palette.darkMutedSwatch?.rgb?.let { Color(it) }
                    ?: palette.mutedSwatch?.rgb?.let { Color(it) }
                    ?: PixelIndigo

                val deepTop = lerp(vibrant, ObsidianBackground, 0.58f)
                val deepMid = lerp(muted, ObsidianBackground, 0.68f)
                val boostedAccent = lerp(vibrant, Color.White, 0.12f)

                DynamicAlbumPalette(
                    accent = boostedAccent,
                    secondaryAccent = lerp(muted, Color.White, 0.18f),
                    ambientTop = deepTop,
                    ambientMid = deepMid,
                    ambientBottom = ObsidianBackground,
                    onAccent = Color.White
                )
            }.getOrDefault(DynamicAlbumPalette.Default)
        }
    }
}
