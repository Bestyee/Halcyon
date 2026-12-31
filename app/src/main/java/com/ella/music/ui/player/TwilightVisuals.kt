package com.ella.music.ui.player

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ella.music.R
import com.ella.music.data.RawWaveformCache
import com.ella.music.data.model.Song
import com.ella.music.data.model.playlistIdentityKey
import com.ella.music.player.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
internal data class TwilightCoverPalette(
    val accent: Color,
    val warm: Color,
    val deep: Color,
    val ink: Color,
    val luma: Float,
    val baseColor: Color,
    val meshColors: List<Color>,
    val aura1: Color,
    val aura2: Color,
    val glowBand: Color,
    val glowText: Color,
    val glowDot: Color,
    val fluteScrimAlpha: Float,
    val halfDiscScrimAlpha: Float
) {
    companion object {
        val Default = TwilightCoverPalette(
            accent = hslColor(224f, 0.24f, 0.43f),
            warm = hslColor(23f, 0.50f, 0.66f),
            deep = hslColor(236f, 0.27f, 0.13f),
            ink = hslColor(224f, 0.58f, 0.90f),
            luma = 0.35f,
            baseColor = Color(0xFF131523),
            meshColors = listOf(
                Color(0xFF344268),
                Color(0xFF7C546C),
                Color(0xFF222A4A),
                Color(0xFF563E5C),
                Color(0xFF444E70)
            ),
            aura1 = hslColor(224f, 0.52f, 0.58f, 0.36f),
            aura2 = hslColor(262f, 0.46f, 0.56f, 0.28f),
            glowBand = hslColor(224f, 0.44f, 0.74f, 0.15f),
            glowText = hslColor(224f, 0.48f, 0.82f, 0.42f),
            glowDot = hslColor(224f, 0.42f, 0.92f),
            fluteScrimAlpha = 0.26f,
            halfDiscScrimAlpha = 0.28f
        )
    }
}

private val twilightPaletteCache = LruCache<String, TwilightCoverPalette>(24)
private val frostedFlutedCache = LruCache<String, ImageBitmap>(12)

private fun twilightArtworkCacheKey(song: Song?, bitmap: Bitmap?): String {
    val songKey = song?.playlistIdentityKey().orEmpty()
    val bmpId = bitmap?.let { System.identityHashCode(it) } ?: 0
    return "$songKey#$bmpId"
}

@Composable
internal fun rememberTwilightCoverPalette(
    song: Song?,
    bitmap: Bitmap?
): TwilightCoverPalette {
    val cacheKey = remember(song?.playlistIdentityKey(), bitmap) { twilightArtworkCacheKey(song, bitmap) }
    val cached = remember(cacheKey) { twilightPaletteCache.get(cacheKey) }
    val state by produceState(initialValue = cached ?: TwilightCoverPalette.Default, key1 = cacheKey) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        val bmp = bitmap
        if (bmp == null || bmp.isRecycled) {
            value = TwilightCoverPalette.Default
            return@produceState
        }
        val extracted = withContext(Dispatchers.Default) {
            extractTwilightCoverPalette(bmp)
        }
        twilightPaletteCache.put(cacheKey, extracted)
        value = extracted
    }
    return state
}

@Composable
internal fun rememberFrostedFlutedBitmap(
    song: Song?,
    bitmap: Bitmap?,
    palette: TwilightCoverPalette,
    enabled: Boolean
): ImageBitmap? {
    val cacheKey = remember(song?.playlistIdentityKey(), bitmap) { twilightArtworkCacheKey(song, bitmap) }
    val cached = remember(cacheKey) { frostedFlutedCache.get(cacheKey) }
    val state by produceState<ImageBitmap?>(initialValue = cached, key1 = cacheKey, key2 = enabled) {
        if (!enabled) return@produceState
        if (cached != null) {
            value = cached
            return@produceState
        }
        val bmp = bitmap
        if (bmp == null || bmp.isRecycled) {
            value = null
            return@produceState
        }
        val baked = withContext(Dispatchers.Default) {
            bakeFrostedFlutedBitmap(bmp, palette)
        }
        if (baked != null) {
            frostedFlutedCache.put(cacheKey, baked)
        }
        value = baked
    }
    return state
}

private fun extractTwilightCoverPalette(source: Bitmap): TwilightCoverPalette {
    val scaled = try {
        Bitmap.createScaledBitmap(source, 32, 32, true)
    } catch (_: Throwable) {
        return TwilightCoverPalette.Default
    }
    val pixels = IntArray(32 * 32)
    scaled.getPixels(pixels, 0, 32, 0, 0, 32, 32)
    if (scaled !== source) scaled.recycle()

    val binW = FloatArray(24)
    val binD = FloatArray(24)
    val binL = FloatArray(24)
    val zoneR = FloatArray(5)
    val zoneG = FloatArray(5)
    val zoneB = FloatArray(5)
    val zoneW = FloatArray(5)
    var lumaSum = 0f

    for (y in 0 until 32) {
        for (x in 0 until 32) {
            val px = pixels[y * 32 + x]
            val r = AndroidColor.red(px)
            val g = AndroidColor.green(px)
            val b = AndroidColor.blue(px)
            val hi = max(r, max(g, b))
            val lo = min(r, min(g, b))
            val d = hi - lo
            val l = (hi + lo) / 510f
            val yLuma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            lumaSum += yLuma

            val sat = if (hi > 0) d.toFloat() / hi.toFloat() else 0f
            val zw = 0.16f + sat.pow(1.35f) * 2.4f * (0.35f + sin(yLuma.coerceIn(0f, 1f) * PI).toFloat() * 0.65f)
            val q = (if (y < 16) 0 else 2) + (if (x < 16) 0 else 1)
            zoneR[q] += r * zw
            zoneG[q] += g * zw
            zoneB[q] += b * zw
            zoneW[q] += zw
            if (x in 7..24 && y in 7..24) {
                zoneR[4] += r * zw
                zoneG[4] += g * zw
                zoneB[4] += b * zw
                zoneW[4] += zw
            }

            if (d < 14 || l < 0.09f || l > 0.91f) continue
            val h = when (hi) {
                r -> (g - b).toFloat() / d
                g -> 2f + (b - r).toFloat() / d
                else -> 4f + (r - g).toFloat() / d
            }
            val bucket = ((h * 4f).roundToInt() % 24 + 24) % 24
            val weight = sqrt(d.toFloat()) * sin(l * PI).toFloat()
            binW[bucket] += weight
            binD[bucket] += d * weight
            binL[bucket] += l * weight
        }
    }

    val luma = (lumaSum / 1024f).coerceIn(0f, 1f)
    var bestIdx = 0
    for (k in 1 until 24) {
        if (binW[k] > binW[bestIdx]) bestIdx = k
    }
    var hue = 224f
    var hue2 = 262f
    var rich = 28f
    var light = 49f
    if (binW[bestIdx] > 0f) {
        hue = bestIdx * 15f
        rich = min(61f, 26f + (binD[bestIdx] / binW[bestIdx]) * 0.23f)
        light = 44f + (binL[bestIdx] / binW[bestIdx]) * 18f
        var altIdx = -1
        var altW = 0f
        for (k in 0 until 24) {
            val dist = min(abs(k - bestIdx), 24 - abs(k - bestIdx))
            if (dist >= 3 && binW[k] > altW) {
                altW = binW[k]
                altIdx = k
            }
        }
        hue2 = if (altIdx >= 0) altIdx * 15f else (hue + 38f) % 360f
    }

    val meshColors = List(5) { idx ->
        val sw = zoneW[idx]
        if (sw <= 0f) {
            Color(0xFF2A304A)
        } else {
            val (zh, zs, zl) = rgbToHsl(zoneR[idx] / sw, zoneG[idx] / sw, zoneB[idx] / sw)
            hslColor(
                h = zh,
                s = (zs * 1.16f).coerceIn(0.26f, 0.84f),
                l = (zl * 0.86f + 0.06f).coerceIn(0.17f, 0.48f)
            )
        }
    }

    val accent = hslColor(hue, (rich * 0.8f) / 100f, (light - 6f) / 100f)
    val warmHue = if (hue > 60f && hue < 285f) 23f else (hue + 18f) % 360f
    val warm = hslColor(warmHue, 0.50f, 0.66f)
    val deepHue = 251f + sin(hue * PI / 180.0).toFloat() * 22f
    val deep = hslColor(deepHue, 0.27f, 0.13f)
    val ink = hslColor(hue, 0.58f, 0.90f)
    val baseColor = hslColor(hue, min(0.42f, (rich / 100f) * 0.7f), 0.10f)

    val darkLift = ((0.31f - luma) / 0.21f).coerceIn(0f, 1f)
    val brightGuard = ((luma - 0.36f) / 0.34f).coerceIn(0f, 1f)
    val fluteScrim = (0.24f - darkLift * 0.04f + brightGuard * 0.20f).coerceIn(0.18f, 0.48f)
    val halfDiscScrim = (0.28f - darkLift * 0.06f + brightGuard * 0.20f).coerceIn(0.20f, 0.50f)

    return TwilightCoverPalette(
        accent = accent,
        warm = warm,
        deep = deep,
        ink = ink,
        luma = luma,
        baseColor = baseColor,
        meshColors = meshColors,
        aura1 = hslColor(hue, min(0.82f, (rich + 24f) / 100f), 0.58f, 0.36f),
        aura2 = hslColor(hue2, min(0.78f, (rich + 18f) / 100f), 0.56f, 0.28f),
        glowBand = hslColor(hue, min(0.72f, (rich + 16f) / 100f), 0.74f, 0.15f),
        glowText = hslColor(hue, min(0.76f, (rich + 18f) / 100f), 0.82f, 0.42f),
        glowDot = hslColor(hue, 0.42f, 0.92f),
        fluteScrimAlpha = fluteScrim,
        halfDiscScrimAlpha = halfDiscScrim
    )
}

/**
 * Bakes the softened frosted fluted-glass backdrop once per cover on a background thread:
 * center-crop with adaptive luminance lift -> pre-soften -> 18 cylindrical refraction ribs
 * -> subtle etched-glass bevels -> final horizontal frost blur so rendering stays 120fps.
 */
private fun bakeFrostedFlutedBitmap(source: Bitmap, palette: TwilightCoverPalette): ImageBitmap? {
    val sw = 144
    val sh = 288
    val outW = 288
    val outH = 576
    val ribs = 18
    val ribW = outW.toFloat() / ribs

    val working = try {
        Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
    } catch (_: Throwable) {
        return null
    }
    val darkLift = ((0.30f - palette.luma) / 0.22f).coerceIn(0f, 1f)
    val brightGuard = ((palette.luma - 0.38f) / 0.34f).coerceIn(0f, 1f)
    val bright = 0.88f + darkLift * 0.24f - brightGuard * 0.24f
    val sat = 1.18f + darkLift * 0.16f

    val cm = ColorMatrix().apply { setSaturation(sat) }
    val brightMatrix = ColorMatrix(
        floatArrayOf(
            bright, 0f, 0f, 0f, 0f,
            0f, bright, 0f, 0f, 0f,
            0f, 0f, bright, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    cm.postConcat(brightMatrix)

    val srcW = source.width.coerceAtLeast(1)
    val srcH = source.height.coerceAtLeast(1)
    val scale = max(sw.toFloat() / srcW, sh.toFloat() / srcH)
    val cropW = (sw / scale).roundToInt().coerceIn(1, srcW)
    val cropH = (sh / scale).roundToInt().coerceIn(1, srcH)
    val cropLeft = (srcW - cropW) / 2
    val cropTop = (srcH - cropH) / 2

    AndroidCanvas(working).drawBitmap(
        source,
        Rect(cropLeft, cropTop, cropLeft + cropW, cropTop + cropH),
        Rect(0, 0, sw, sh),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
    )

    val srcPixels = IntArray(sw * sh)
    working.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)
    working.recycle()
    fastBoxBlur(srcPixels, sw, sh, radius = 6)

    val outPixels = IntArray(outW * outH)
    val srcRibSpan = sw.toFloat() / ribs
    for (x in 0 until outW) {
        val rib = min(ribs - 1, (x / ribW).toInt())
        val u = ((x - rib * ribW) / ribW) * 2f - 1f
        val centerSrc = ((rib + 0.5f) / ribs) * sw
        val refractedX = (centerSrc + sin(u * PI * 0.5).toFloat() * srcRibSpan * 1.08f)
            .roundToInt()
            .coerceIn(0, sw - 1)
        val yCurve = (1f - u * u) * 3f
        val spanY = outH + yCurve * 2f
        for (y in 0 until outH) {
            val srcY = (((y + yCurve) / spanY) * sh).toInt().coerceIn(0, sh - 1)
            outPixels[y * outW + x] = srcPixels[srcY * sw + refractedX]
        }
    }

    val outBitmap = try {
        Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    } catch (_: Throwable) {
        return null
    }
    outBitmap.setPixels(outPixels, 0, outW, 0, 0, outW, outH)

    val canvas = AndroidCanvas(outBitmap)
    val ribPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val stopColors = intArrayOf(
        AndroidColor.argb(22, 4, 4, 12),
        AndroidColor.argb(4, 255, 255, 255),
        AndroidColor.argb(11, 255, 255, 255),
        AndroidColor.argb(2, 255, 255, 255),
        AndroidColor.argb(6, 4, 4, 12),
        AndroidColor.argb(18, 4, 4, 12)
    )
    val stopPositions = floatArrayOf(0f, 0.18f, 0.32f, 0.55f, 0.86f, 1f)
    for (r in 0 until ribs) {
        val x0 = r * ribW
        ribPaint.shader = LinearGradient(x0, 0f, x0 + ribW, 0f, stopColors, stopPositions, Shader.TileMode.CLAMP)
        canvas.drawRect(x0, 0f, x0 + ribW + 0.5f, outH.toFloat(), ribPaint)
    }

    // Final light etched-glass frost pass softens rib seams cleanly across all Android versions.
    outBitmap.getPixels(outPixels, 0, outW, 0, 0, outW, outH)
    fastHorizontalBlur(outPixels, outW, outH, radius = 3)
    outBitmap.setPixels(outPixels, 0, outW, 0, 0, outW, outH)

    return outBitmap.asImageBitmap()
}

private fun fastBoxBlur(pixels: IntArray, w: Int, h: Int, radius: Int) {
    if (radius <= 0) return
    val temp = IntArray(pixels.size)
    repeat(2) {
        horizontalPass(pixels, temp, w, h, radius)
        verticalPass(temp, pixels, w, h, radius)
    }
}

private fun fastHorizontalBlur(pixels: IntArray, w: Int, h: Int, radius: Int) {
    if (radius <= 0) return
    val temp = IntArray(pixels.size)
    horizontalPass(pixels, temp, w, h, radius)
    horizontalPass(temp, pixels, w, h, radius)
}

private fun horizontalPass(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val px = src[row + i.coerceIn(0, w - 1)]
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addPx = src[row + (x + radius + 1).coerceIn(0, w - 1)]
            val subPx = src[row + (x - radius).coerceIn(0, w - 1)]
            rSum += ((addPx shr 16) and 0xFF) - ((subPx shr 16) and 0xFF)
            gSum += ((addPx shr 8) and 0xFF) - ((subPx shr 8) and 0xFF)
            bSum += (addPx and 0xFF) - (subPx and 0xFF)
        }
    }
}

private fun verticalPass(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (x in 0 until w) {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val px = src[i.coerceIn(0, h - 1) * w + x]
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val addPx = src[(y + radius + 1).coerceIn(0, h - 1) * w + x]
            val subPx = src[(y - radius).coerceIn(0, h - 1) * w + x]
            rSum += ((addPx shr 16) and 0xFF) - ((subPx shr 16) and 0xFF)
            gSum += ((addPx shr 8) and 0xFF) - ((subPx shr 8) and 0xFF)
            bSum += (addPx and 0xFF) - (subPx and 0xFF)
        }
    }
}

@Composable
internal fun TwilightSkyBackground(
    palette: TwilightCoverPalette,
    modifier: Modifier = Modifier
) {
    val accent by animateColorAsState(palette.accent, tween(750), label = "twAccent")
    val warm by animateColorAsState(palette.warm, tween(750), label = "twWarm")
    val deep by animateColorAsState(palette.deep, tween(750), label = "twDeep")

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF405378),
                    0.48f to Color(0xFF976875),
                    0.75f to Color(0xFF4D3655),
                    1f to deep
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.4f, size.height)
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(accent, Color.Transparent),
                center = Offset(0f, size.height * 0.17f),
                radius = max(size.width * 1.15f, size.height * 0.72f)
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(warm, Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 0.28f),
                radius = max(size.width * 0.92f, size.height * 0.52f)
            )
        )
        drawRect(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0x36121023),
                    0.25f to Color.Transparent,
                    0.52f to Color(0x6327172F),
                    0.96f to deep
                )
            )
        )
    }
}

@Composable
internal fun FrostedFlutedBackground(
    flutedBitmap: ImageBitmap?,
    palette: TwilightCoverPalette,
    energy: Float,
    verticalShiftPx: Float,
    modifier: Modifier = Modifier
) {
    val aura1 by animateColorAsState(palette.aura1, tween(700), label = "fluteAura1")
    val aura2 by animateColorAsState(palette.aura2, tween(700), label = "fluteAura2")
    Box(modifier = modifier.fillMaxSize()) {
        TwilightSkyBackground(palette = palette)
        Crossfade(
            targetState = flutedBitmap,
            animationSpec = tween(520),
            label = "flutedCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { bmp ->
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.92f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                            translationY = verticalShiftPx
                        }
                )
            }
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val auraScale = (0.58f + energy * 0.42f).coerceIn(0.45f, 1f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(aura1.copy(alpha = aura1.alpha * auraScale * 0.72f), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.24f),
                    radius = size.width * 0.95f
                ),
                blendMode = BlendMode.Screen
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(aura2.copy(alpha = aura2.alpha * auraScale * 0.72f), Color.Transparent),
                    center = Offset(size.width * 0.84f, size.height * 0.74f),
                    radius = size.width * 1.05f
                ),
                blendMode = BlendMode.Screen
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF080712).copy(alpha = palette.fluteScrimAlpha),
                        Color(0xFF070610).copy(alpha = 0.46f)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.48f),
                    radius = max(size.width, size.height) * 0.74f
                )
            )
            drawRect(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0x8F080712),
                        0.20f to Color(0x1F080712),
                        0.76f to Color(0x24080712),
                        1f to Color(0xD606050E)
                    )
                )
            )
        }
    }
}

@Composable
internal fun HalfDiscAmbientMeshBackground(
    palette: TwilightCoverPalette,
    playing: Boolean,
    active: Boolean,
    energy: Float,
    modifier: Modifier = Modifier
) {
    val base by animateColorAsState(palette.baseColor, tween(750), label = "meshBase")
    val c0 by animateColorAsState(palette.meshColors.getOrElse(0) { Color(0xFF344268) }, tween(750), label = "m0")
    val c1 by animateColorAsState(palette.meshColors.getOrElse(1) { Color(0xFF7C546C) }, tween(750), label = "m1")
    val c2 by animateColorAsState(palette.meshColors.getOrElse(2) { Color(0xFF222A4A) }, tween(750), label = "m2")
    val c3 by animateColorAsState(palette.meshColors.getOrElse(3) { Color(0xFF563E5C) }, tween(750), label = "m3")
    val c4 by animateColorAsState(palette.meshColors.getOrElse(4) { Color(0xFF444E70) }, tween(750), label = "m4")

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, active) {
        if (!active) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                } else if (now - lastNanos >= 33_000_000L) {
                    val dtSec = ((now - lastNanos).coerceAtMost(90_000_000L)) / 1_000_000_000f
                    phase += dtSec * if (playing) 0.34f else 0.06f
                    lastNanos = now
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(base)
        val p = phase
        val maxDim = max(size.width, size.height)
        val blobs = listOf(
            Triple(c0, Offset(size.width * (0.24f + sin(p * 0.72f) * 0.16f), size.height * (0.22f + cos(p * 0.54f) * 0.12f)), 0.74f),
            Triple(c1, Offset(size.width * (0.78f + cos(p * 0.63f) * 0.15f), size.height * (0.26f + sin(p * 0.78f) * 0.14f)), 0.70f),
            Triple(c2, Offset(size.width * (0.26f + cos(p * 0.58f + 1.4f) * 0.16f), size.height * (0.78f + sin(p * 0.49f) * 0.12f)), 0.76f),
            Triple(c3, Offset(size.width * (0.76f + sin(p * 0.67f + 2.2f) * 0.15f), size.height * (0.74f + cos(p * 0.61f) * 0.14f)), 0.72f),
            Triple(c4, Offset(size.width * (0.50f + sin(p * 0.44f + 3.1f) * 0.18f), size.height * (0.48f + cos(p * 0.52f + 0.8f) * 0.14f)), 0.62f + energy * 0.10f)
        )
        blobs.forEachIndexed { idx, (color, center, scale) ->
            val alpha = if (idx == 4) 0.54f + energy * 0.16f else 0.68f
            drawRect(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to color.copy(alpha = alpha.coerceIn(0f, 1f)),
                        0.55f to color.copy(alpha = (alpha * 0.46f).coerceIn(0f, 1f)),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = maxDim * scale * 0.68f
                )
            )
        }
        // Soft top spotlight framing the peeking spinning half-disc.
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0x18FFFFFF), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.08f),
                radius = size.width * 0.72f
            )
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF080712).copy(alpha = palette.halfDiscScrimAlpha),
                    Color(0xFF070510).copy(alpha = 0.64f)
                ),
                center = Offset(size.width * 0.5f, size.height * 0.54f),
                radius = maxDim * 0.76f
            )
        )
        drawRect(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0x6B080712),
                    0.32f to Color(0x28080712),
                    1f to Color(0xD606050F)
                )
            )
        )
    }
}

@Composable
internal fun rememberTwilightAudioEnergy(playing: Boolean, active: Boolean): State<Float> {
    val energy = remember { mutableFloatStateOf(0.38f) }
    LaunchedEffect(playing, active) {
        if (!active || !playing) {
            energy.floatValue = 0.36f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                } else if (now - lastNanos >= 33_000_000L) {
                    val peak = PlaybackService.playbackLevel().coerceIn(0f, 1f)
                    val cur = energy.floatValue
                    val alpha = if (peak > cur) 0.45f else 0.16f
                    energy.floatValue = (cur + (peak - cur) * alpha).coerceIn(0.18f, 1f)
                    lastNanos = now
                }
            }
        }
    }
    return energy
}

@Composable
internal fun rememberTwilightWaveformBars(song: Song?, count: Int = 44): State<FloatArray> {
    val context = LocalContext.current
    val fallback = remember(song?.id, song?.path, count) {
        buildTwilightFallbackBars(song?.let { "${it.id}:${it.title}:${it.path}" } ?: "twilight", count)
    }
    return produceState(initialValue = fallback, key1 = song?.id, key2 = song?.path, key3 = count) {
        val target = song ?: return@produceState
        val cached = withContext(Dispatchers.IO) { RawWaveformCache.tryReadCached(context, target, count) }
        if (cached != null) {
            value = cached
        } else {
            RawWaveformCache.revision.collect {
                RawWaveformCache.peekAvailable(target, count)?.let { value = it }
            }
        }
    }
}

private fun buildTwilightFallbackBars(seedText: String, count: Int): FloatArray {
    var seed = seedText.hashCode().toLong() and 0xFFFFFFFFL
    if (seed == 0L) seed = 42L
    return FloatArray(count) { i ->
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val rnd = (seed.toFloat() / 0xFFFFFFFFL.toFloat())
        val wave = 0.45f + 0.30f * sin(i * 0.46f) + 0.15f * cos(i * 1.13f)
        (wave * 0.65f + rnd * 0.35f).coerceIn(0.18f, 0.96f)
    }
}

@Composable
internal fun TwilightQuietWaveformBar(
    song: Song?,
    progress: Float,
    playing: Boolean,
    active: Boolean,
    energy: Float,
    inkColor: Color,
    allowTapSeek: Boolean,
    onScrubActiveChange: (Boolean) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars by rememberTwilightWaveformBars(song, count = 44)
    var dragRatio by remember { mutableStateOf<Float?>(null) }
    val displayProgress = (dragRatio ?: progress).coerceIn(0f, 1f)
    val latestSeek by rememberUpdatedState(onSeek)
    val latestScrubChange by rememberUpdatedState(onScrubActiveChange)
    val scrubLabel = stringResource(R.string.home_playback_position)

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, active) {
        if (!playing || !active) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) lastNanos = now
                else if (now - lastNanos >= 33_000_000L) {
                    phase += ((now - lastNanos).coerceAtMost(80_000_000L)) / 1_000_000_000f
                    lastNanos = now
                }
            }
        }
    }

    val gestureMod = Modifier
        .semantics {
            contentDescription = scrubLabel
            progressBarRangeInfo = ProgressBarRangeInfo(displayProgress, 0f..1f)
            setProgress { latestSeek(it.coerceIn(0f, 1f)); true }
        }
        .pointerInput(allowTapSeek) {
            if (!allowTapSeek) return@pointerInput
            detectTapGestures { offset ->
                if (size.width > 0) latestSeek((offset.x / size.width).coerceIn(0f, 1f))
            }
        }
        .pointerInput(Unit) {
            var ratio = 0f
            detectHorizontalDragGestures(
                onDragStart = { offset ->
                    if (size.width > 0) {
                        ratio = (offset.x / size.width).coerceIn(0f, 1f)
                        dragRatio = ratio
                        latestScrubChange(true)
                    }
                },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                        dragRatio = ratio
                    }
                },
                onDragEnd = {
                    dragRatio = null
                    latestScrubChange(false)
                    latestSeek(ratio)
                },
                onDragCancel = {
                    dragRatio = null
                    latestScrubChange(false)
                }
            )
        }

    Canvas(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .height(54.dp)
            .then(gestureMod)
    ) {
        val count = bars.size
        if (count <= 0) return@Canvas
        val step = size.width / count
        val stroke = (step * 0.54f).coerceAtLeast(2.dp.toPx())
        val isScrubbing = dragRatio != null
        val midY = size.height / 2f
        for (i in 0 until count) {
            val u = (i + 0.5f) / count
            val x = u * size.width
            val dist = abs(2f * u - 1f)
            val ripple = if (playing && active) {
                (0.55f + 0.45f * sin(phase * 3.8f - dist * 5.2f)) * (0.42f + 0.58f * energy)
            } else {
                0.44f
            }
            val taper = 0.16f + 0.84f * cos(dist * PI.toFloat() * 0.5f).coerceAtLeast(0f).pow(1.25f)
            val edgeFade = when {
                u < 0.13f -> 0.2f + (u / 0.13f) * 0.8f
                u > 0.87f -> 0.2f + ((1f - u) / 0.13f) * 0.8f
                else -> 1f
            }
            val amp = (0.20f + 0.80f * bars[i]) * (0.44f + 0.56f * ripple) + 0.14f * ripple
            val half = (size.height * 0.41f * taper * amp).coerceAtLeast(2.dp.toPx())
            val played = ((displayProgress - u) * count + 0.5f).coerceIn(0f, 1f)
            val baseAlpha = if (isScrubbing) 0.38f else 0.28f
            val boostAlpha = if (isScrubbing) 0.58f else 0.48f
            val barColor = if (played > 0f) Color.White else inkColor
            drawLine(
                color = barColor.copy(alpha = ((baseAlpha + played * boostAlpha) * edgeFade).coerceIn(0f, 1f)),
                start = Offset(x, midY - half),
                end = Offset(x, midY + half),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
internal fun TwilightCompactWaveformRow(
    song: Song?,
    currentPositionMs: Long,
    durationMs: Long,
    playing: Boolean,
    active: Boolean,
    energy: Float,
    inkColor: Color,
    allowTapSeek: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bars by rememberTwilightWaveformBars(song, count = 42)
    var dragRatio by remember { mutableStateOf<Float?>(null) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val baseProgress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayProgress = (dragRatio ?: baseProgress).coerceIn(0f, 1f)
    val displayPositionMs = (displayProgress * safeDuration).toLong()
    val latestSeek by rememberUpdatedState(onSeek)
    val scrubLabel = stringResource(R.string.home_playback_position)

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, active) {
        if (!playing || !active) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) lastNanos = now
                else if (now - lastNanos >= 33_000_000L) {
                    phase += ((now - lastNanos).coerceAtMost(80_000_000L)) / 1_000_000_000f
                    lastNanos = now
                }
            }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth().height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = formatTwilightClock(displayPositionMs),
            color = Color.White.copy(alpha = if (dragRatio != null) 0.96f else 0.72f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Start,
            modifier = Modifier.widthIn(min = 36.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .semantics {
                    contentDescription = scrubLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(displayProgress, 0f..1f)
                    setProgress { latestSeek(it.coerceIn(0f, 1f)); true }
                }
                .pointerInput(allowTapSeek) {
                    if (!allowTapSeek) return@pointerInput
                    detectTapGestures { offset ->
                        if (size.width > 0) latestSeek((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    var ratio = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width > 0) {
                                ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                dragRatio = ratio
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                dragRatio = ratio
                            }
                        },
                        onDragEnd = {
                            dragRatio = null
                            latestSeek(ratio)
                        },
                        onDragCancel = { dragRatio = null }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = bars.size
                if (count <= 0) return@Canvas
                val step = size.width / count
                val stroke = (step * 0.48f).coerceAtLeast(1.8.dp.toPx())
                val isScrubbing = dragRatio != null
                val midY = size.height / 2f
                for (i in 0 until count) {
                    val u = (i + 0.5f) / count
                    val x = u * size.width
                    val localPulse = if (playing && active) {
                        val dist = abs(u - displayProgress)
                        (0.56f + 0.44f * sin(phase * 4.2f - dist * 8f)) * (0.45f + 0.55f * energy)
                    } else {
                        0.44f
                    }
                    val amp = (0.24f + 0.76f * bars[i]) * (0.52f + 0.48f * localPulse)
                    val half = (size.height * 0.40f * amp).coerceAtLeast(1.8.dp.toPx())
                    val played = ((displayProgress - u) * count + 0.5f).coerceIn(0f, 1f)
                    val alpha = (if (isScrubbing) 0.36f else 0.24f) + played * (if (isScrubbing) 0.62f else 0.68f)
                    drawLine(
                        color = (if (played > 0f) Color.White else inkColor).copy(alpha = alpha.coerceIn(0f, 1f)),
                        start = Offset(x, midY - half),
                        end = Offset(x, midY + half),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Text(
            text = formatTwilightClock(durationMs),
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 36.dp)
        )
    }
}

internal fun formatTwilightClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return "%02d:%02d".format(minutes, seconds)
}

private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val rf = (r / 255f).coerceIn(0f, 1f)
    val gf = (g / 255f).coerceIn(0f, 1f)
    val bf = (b / 255f).coerceIn(0f, 1f)
    val hi = max(rf, max(gf, bf))
    val lo = min(rf, min(gf, bf))
    val d = hi - lo
    val l = (hi + lo) / 2f
    if (d <= 0.0001f) return Triple(0f, 0f, l)
    val s = d / (1f - abs(2f * l - 1f))
    val h = when (hi) {
        rf -> ((gf - bf) / d + if (gf < bf) 6f else 0f) * 60f
        gf -> ((bf - rf) / d + 2f) * 60f
        else -> ((rf - gf) / d + 4f) * 60f
    }
    return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslColor(h: Float, s: Float, l: Float, alpha: Float = 1f): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val lig = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * lig - 1f)) * sat
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = lig - c / 2f
    val (r, g, b) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f)
    )
}
