package com.shiwanju.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.*

private data class XingtuAdjustItem(val key: String, val title: String, val min: Float = -100f, val max: Float = 100f)
private val xingtuAdjustGroups = linkedMapOf(
    "光效" to listOf(
        XingtuAdjustItem("brightness","亮度"), XingtuAdjustItem("contrast","对比度"),
        XingtuAdjustItem("exposure","曝光"), XingtuAdjustItem("highlights","高光"),
        XingtuAdjustItem("shadows","暗部"), XingtuAdjustItem("ambiance","氛围")
    ),
    "色彩" to listOf(
        XingtuAdjustItem("saturation","饱和度"), XingtuAdjustItem("vibrance","自然饱和度"),
        XingtuAdjustItem("temperature","色温"), XingtuAdjustItem("tint","色调"),
        XingtuAdjustItem("dehaze","去灰",0f,100f), XingtuAdjustItem("fade","褪色",0f,100f)
    ),
    "细节" to listOf(
        XingtuAdjustItem("sharpen","锐化",0f,100f), XingtuAdjustItem("clarity","清晰度"),
        XingtuAdjustItem("grain","颗粒",0f,100f), XingtuAdjustItem("vignette","暗角",0f,100f)
    ),
    "光影" to listOf(
        XingtuAdjustItem("naturalLight","自然光",0f,100f), XingtuAdjustItem("lowLight","弱光",0f,100f),
        XingtuAdjustItem("backlight","逆光"), XingtuAdjustItem("moodLight","氛围光")
    )
)

/** Android implementation of the photo repository's adjustment controls.
 *  Preview uses a downsampled bitmap; confirmation renders from the untouched source. */
@Composable
fun XingtuV4ColorAdjustEditor(
    source: Bitmap,
    onCancel: () -> Unit,
    onPreview: (Bitmap) -> Unit,
    onConfirm: (Bitmap) -> Unit
) {
    var group by remember { mutableStateOf("光效") }
    var values by remember(source) { mutableStateOf(emptyMap<String, Float>()) }
    var previewBitmap by remember(source) { mutableStateOf(source) }
    val currentItems = xingtuAdjustGroups[group].orEmpty()
    val scope = rememberCoroutineScope()
    var rendering by remember { mutableStateOf(false) }

    LaunchedEffect(source, values) {
        delay(90)
        val preview = withContext(Dispatchers.Default) {
            val ratio = min(1f, 1100f / max(source.width, source.height).toFloat())
            val small = if (ratio < 1f) Bitmap.createScaledBitmap(source, (source.width * ratio).toInt().coerceAtLeast(1), (source.height * ratio).toInt().coerceAtLeast(1), true) else source
            XingtuV4ColorAdjustEngine.render(small, values)
        }
        previewBitmap = preview
        onPreview(preview)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF111111))) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("取消", color = Color.White) }
            Spacer(Modifier.weight(1f))
            Text("调色", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                scope.launch {
                    rendering = true
                    val result = withContext(Dispatchers.Default) { XingtuV4ColorAdjustEngine.render(source, values) }
                    onConfirm(result)
                    rendering = false
                }
            }, enabled = !rendering) { Text(if (rendering) "处理中…" else "确定", color = Color(0xFF80B5FF), fontWeight = FontWeight.SemiBold) }
        }
        Row(Modifier.fillMaxWidth().height(44.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            xingtuAdjustGroups.keys.forEach { item ->
                TextButton(onClick = { group = item }) {
                    Text(item, color = if (group == item) Color(0xFF80B5FF) else Color.LightGray, fontSize = 13.sp)
                }
            }
        }
        Image(bitmap = previewBitmap.asImageBitmap(), contentDescription = "调色实时预览", modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), contentScale = ContentScale.Fit)
        Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            currentItems.forEach { item ->
                val value = values[item.key] ?: 0f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, color = Color(0xFFE6E6E6), fontSize = 13.sp, modifier = Modifier.width(76.dp))
                    Slider(
                        value = value, onValueChange = { next ->
                            values = values.toMutableMap().apply { if (abs(next) < 0.6f) remove(item.key) else put(item.key, next) }
                        }, valueRange = item.min..item.max, modifier = Modifier.weight(1f)
                    )
                    Text(value.roundToInt().toString(), color = Color.White, fontSize = 12.sp, modifier = Modifier.width(34.dp))
                    TextButton(onClick = { values = values.toMutableMap().apply { remove(item.key) } }, contentPadding = PaddingValues(0.dp)) {
                        Text("↺", color = Color(0xFF9AA0A6), fontSize = 17.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { values = emptyMap() }) { Text("重置全部", color = Color.LightGray) }
        }
    }
}

private object XingtuV4ColorAdjustEngine {
    fun render(source: Bitmap, p: Map<String, Float>): Bitmap {
        if (p.isEmpty()) return source.copy(Bitmap.Config.ARGB_8888, true)
        val w = source.width; val h = source.height
        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = IntArray(w)
        val out = IntArray(w)
        val exposure = 2.0.pow((p["exposure"] ?: 0f) / 100.0).toFloat()
        val brightness = (p["brightness"] ?: 0f) / 100f
        val contrast = 1f + (p["contrast"] ?: 0f) / 100f
        val saturation = 1f + (p["saturation"] ?: 0f) / 100f
        val vibrance = (p["vibrance"] ?: 0f) / 100f
        val temperature = (p["temperature"] ?: 0f) / 100f
        val tint = (p["tint"] ?: 0f) / 100f
        val highlights = (p["highlights"] ?: 0f) / 100f
        val shadows = (p["shadows"] ?: 0f) / 100f
        val fade = (p["fade"] ?: 0f) / 100f
        val dehaze = (p["dehaze"] ?: 0f) / 100f
        val vignette = (p["vignette"] ?: 0f) / 100f
        val grain = (p["grain"] ?: 0f) / 100f
        val sharpen = (p["sharpen"] ?: 0f) / 100f
        val clarity = (p["clarity"] ?: 0f) / 100f
        val low = (p["lowLight"] ?: 0f) / 100f
        val back = (p["backlight"] ?: 0f) / 100f
        val natural = (p["naturalLight"] ?: 0f) / 100f
        val mood = (p["moodLight"] ?: 0f) / 100f
        val ambiance = (p["ambiance"] ?: 0f) / 100f
        val seed = 0x13579B
        for (y in 0 until h) {
            source.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
            val i = x
            val c = row[i]
            var r = ((c shr 16) and 255) / 255f
            var g = ((c shr 8) and 255) / 255f
            var b = (c and 255) / 255f
            val luma = (0.299f*r + 0.587f*g + 0.114f*b).coerceIn(0f,1f)
            val shadowMask = 1f - smoothstep(0.12f,0.62f,luma)
            val highlightMask = smoothstep(0.42f,0.96f,luma)
            var gain = exposure * (1f + brightness * 0.55f)
            gain *= 1f + shadows * shadowMask * 0.75f
            gain *= 1f - highlights * highlightMask * 0.55f
            gain *= 1f + low * shadowMask * 0.65f + back * (shadowMask - highlightMask) * 0.4f
            gain *= 1f + natural * shadowMask * 0.25f + ambiance * (1f - abs(luma - 0.5f) * 2f) * 0.2f
            r = ((r - 0.5f) * contrast + 0.5f) * gain + fade * 0.10f
            g = ((g - 0.5f) * contrast + 0.5f) * gain + fade * 0.10f
            b = ((b - 0.5f) * contrast + 0.5f) * gain + fade * 0.10f
            r += temperature * 0.16f + tint * 0.045f
            g += tint * 0.025f
            b -= temperature * 0.16f + tint * 0.045f
            val gray = (0.299f*r + 0.587f*g + 0.114f*b)
            val sat = saturation * (1f + vibrance * (1f - abs(2f*luma - 1f)) * 0.65f)
            r = gray + (r-gray)*sat; g = gray + (g-gray)*sat; b = gray + (b-gray)*sat
            val haze = dehaze * 0.18f
            r = (r - haze) / (1f - haze).coerceAtLeast(0.35f)
            g = (g - haze) / (1f - haze).coerceAtLeast(0.35f)
            b = (b - haze) / (1f - haze).coerceAtLeast(0.35f)
            val nx = (x - w/2f) / (w/2f).coerceAtLeast(1f)
            val ny = (y - h/2f) / (h/2f).coerceAtLeast(1f)
            val edge = (nx*nx + ny*ny).coerceAtMost(2f)
            val vignetteFactor = 1f - vignette * edge * 0.42f
            val glow = mood * (1f - highlightMask) * 0.12f
            r = (r * vignetteFactor + glow).coerceIn(0f,1f)
            g = (g * vignetteFactor + glow * 0.92f).coerceIn(0f,1f)
            b = (b * vignetteFactor + glow * 0.78f).coerceIn(0f,1f)
            val pixelIndex = y * w + x
            val noise = if (grain > 0f) ((((pixelIndex * 1103515245 + seed) ushr 16) and 255) / 255f - 0.5f) * grain * 0.12f else 0f
            val detail = 1f + sharpen * 0.15f + clarity * (1f - abs(luma - 0.5f)) * 0.12f
            r = ((r - 0.5f) * detail + 0.5f + noise).coerceIn(0f,1f)
            g = ((g - 0.5f) * detail + 0.5f + noise).coerceIn(0f,1f)
            b = ((b - 0.5f) * detail + 0.5f + noise).coerceIn(0f,1f)
            out[i] = (c and -0x1000000) or ((r*255).roundToInt().coerceIn(0,255) shl 16) or ((g*255).roundToInt().coerceIn(0,255) shl 8) or (b*255).roundToInt().coerceIn(0,255)
            }
            outBitmap.setPixels(out, 0, w, 0, y, w, 1)
        }
        return outBitmap
    }
    private fun smoothstep(a: Float,b: Float,x: Float): Float { val t=((x-a)/(b-a)).coerceIn(0f,1f); return t*t*(3f-2f*t) }
}
