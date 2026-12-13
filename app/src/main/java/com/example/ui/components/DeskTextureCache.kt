package com.example.ui.components

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap as AndroidBitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import com.example.R
import com.example.util.AppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-scoped full-resolution texture & brush cache for the studio desk workspace.
 *
 * Keeps 100% native `drawable-nodpi` resolution and full `ARGB_8888` fidelity (zero downsampling,
 * zero quality loss) while eliminating repeated main-thread resource decodes, pre-uploading bitmaps
 * to the GPU via `prepareToDraw()`, and moving secondary texture decoding (notebook paper, cotton
 * fiber grain, scientific key atlases, fingertip overlay) off the UI thread.
 */
internal object DeskTextureCache {
    private val bitmapCache = ConcurrentHashMap<Int, ImageBitmap>(12)
    private val secondaryWarmed = AtomicBoolean(false)

    @Volatile
    private var cachedChassisSource: ImageBitmap? = null

    @Volatile
    private var cachedChassisTile: Pair<ImageBitmap, ShaderBrush>? = null

    fun getCached(@DrawableRes resId: Int): ImageBitmap? = bitmapCache[resId]

    fun getOrLoad(context: Context, @DrawableRes resId: Int): ImageBitmap {
        bitmapCache[resId]?.let { return it }
        val decoded = decodeFullResolution(context.resources, resId)
        val existing = bitmapCache.putIfAbsent(resId, decoded)
        return existing ?: decoded
    }

    /**
     * Extracts the clean warm pearl-cream brushed tile from the blank top brow of the Casio chassis
     * once per process (zero repeated `Bitmap.createBitmap` allocations across visits).
     */
    fun getOrCreateChassisTile(chassisBitmap: ImageBitmap): Pair<ImageBitmap, ShaderBrush> {
        val cached = cachedChassisTile
        if (cached != null && cachedChassisSource === chassisBitmap) {
            return cached
        }
        synchronized(this) {
            val again = cachedChassisTile
            if (again != null && cachedChassisSource === chassisBitmap) {
                return again
            }
            val src = chassisBitmap.asAndroidBitmap()
            val sx = (src.width * 0.43f).toInt().coerceIn(0, (src.width - 1).coerceAtLeast(0))
            val sy = (src.height * 0.018f).toInt().coerceIn(0, (src.height - 1).coerceAtLeast(0))
            val sw = (src.width * 0.14f).toInt().coerceIn(1, src.width - sx)
            val sh = (src.height * 0.044f).toInt().coerceIn(1, src.height - sy)
            val tileBmp = AndroidBitmap.createBitmap(src, sx, sy, sw, sh)
            runCatching { tileBmp.prepareToDraw() }
            val tile = tileBmp.asImageBitmap()
            val brush = ShaderBrush(ImageShader(tile, TileMode.Mirror, TileMode.Mirror))
            val pair = Pair(tile, brush)
            cachedChassisSource = chassisBitmap
            cachedChassisTile = pair
            return pair
        }
    }

    /**
     * Pre-decodes and GPU-prepares secondary workspace artwork on a background worker thread
     * after the first calculator frame settles so swiping into History, Math Notebook, or
     * Scientific mode never stalls Frame 0 with main-thread bitmap decoding.
     */
    suspend fun warmSecondaryAssets(context: Context) {
        if (!secondaryWarmed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val needsEnglishSmartCap = !AppLocale.isTurkish(appContext)
        withContext(Dispatchers.Default) {
            // 1. Notebook paper + procedural cotton grain (ready before first History/Math swipe)
            runCatching { getOrLoad(appContext, R.drawable.img_ledger_paper) }
            runCatching { CottonPaperGrainCache.brush }
            // 2. Fingertip cutout & scientific coin-flip key atlases
            runCatching { getOrLoad(appContext, R.drawable.img_fingertip_cutout) }
            runCatching { getOrLoad(appContext, R.drawable.img_sci_keys_1st) }
            runCatching { getOrLoad(appContext, R.drawable.img_sci_keys_2nd) }
            runCatching { getOrLoad(appContext, R.drawable.img_sci_key_rad) }
            runCatching { getOrLoad(appContext, R.drawable.img_sci_keys_hyp) }
            if (needsEnglishSmartCap) {
                runCatching { getOrLoad(appContext, R.drawable.img_casio_smart_btn_en) }
            }
        }
    }

    private fun decodeFullResolution(resources: Resources, @DrawableRes resId: Int): ImageBitmap {
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = AndroidBitmap.Config.ARGB_8888
        }
        val raw = runCatching { BitmapFactory.decodeResource(resources, resId, opts) }.getOrNull()
        if (raw != null) {
            runCatching { raw.prepareToDraw() }
            return raw.asImageBitmap()
        }
        // Fallback for JVM/Robolectric test environments where BitmapFactory may stub decodeResource
        return ImageBitmap.imageResource(resources, resId)
    }
}

/**
 * Returns a process-cached full-resolution [ImageBitmap] synchronously (for Frame-1 surfaces).
 */
@Composable
internal fun rememberDeskImageBitmap(@DrawableRes resId: Int): ImageBitmap {
    val context = LocalContext.current
    return remember(context, resId) {
        DeskTextureCache.getOrLoad(context, resId)
    }
}

/**
 * Returns a process-cached full-resolution [ImageBitmap] without blocking Frame 1 when [immediate]
 * is `false`. If already cached (or when [immediate] becomes `true`), returns it synchronously on
 * the same frame with zero flicker.
 */
@Composable
internal fun rememberAsyncDeskImageBitmap(
    @DrawableRes resId: Int,
    immediate: Boolean
): ImageBitmap? {
    val context = LocalContext.current
    var asyncBitmap by remember(resId) {
        mutableStateOf(DeskTextureCache.getCached(resId))
    }
    val resolved = asyncBitmap ?: if (immediate) {
        DeskTextureCache.getOrLoad(context, resId)
    } else {
        null
    }
    LaunchedEffect(context, resId, resolved == null) {
        if (asyncBitmap == null) {
            asyncBitmap = resolved ?: withContext(Dispatchers.Default) {
                DeskTextureCache.getOrLoad(context, resId)
            }
        }
    }
    return resolved
}
