package com.shiwanju.app.xingtu.overlay

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 一次完整的 WebView 组导出。只有所有成员都能安全映射时才允许进入原生编辑器，
 * 避免某个成员导入失败后，用户保存时意外丢失它。
 */
data class XingtuGroupOverlayDocument(
    val groupId: String,
    val name: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val members: List<XingtuGroupMemberSnapshot>,
) {
    fun toOverlayItems(bitmapResolver: (String) -> Bitmap? = { null }): List<OverlayItem>? {
        if (groupId.isBlank() || members.size < 2 || members.any { !it.canEditNatively }) return null
        val converted = members.sortedBy { it.zIndex }.map { it.toOverlayItem(bitmapResolver) ?: return null }
        return converted.takeIf { it.size == members.size }
    }

    companion object {
        fun fromExportJson(json: String): XingtuGroupOverlayDocument? = runCatching {
            val root = JSONObject(json)
            if (!root.optBoolean("ok", false)) return null
            val members = XingtuGroupMemberSnapshot.parseArray(root.getJSONArray("members").toString())
            XingtuGroupOverlayDocument(
                groupId = root.optString("groupId"),
                name = root.optString("name"),
                canvasWidth = root.optInt("canvasWidth", 0),
                canvasHeight = root.optInt("canvasHeight", 0),
                members = members,
            ).takeIf { it.groupId.isNotBlank() && it.members.size >= 2 }
        }.getOrNull()
    }
}

/**
 * WebView 组成员与原生 OverlayItem 之间的稳定数据契约。
 *
 * memberId 始终使用 WebView 的 data-layer-id / data-deco-id；
 * rawHtml 和 sourceJson 用于保留暂未映射到 OverlayItem 的原始属性，
 * 因此本桥接层不会把未知成员内容静默丢弃。
 */
data class XingtuGroupMemberSnapshot(
    val memberId: String,
    val type: String,
    val content: String = "",
    val assetName: String = "",
    val graphicKind: String = "",
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val size: Float = 0.07f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val zIndex: Int = 0,
    val rawHtml: String = "",
    val sourceJson: String = "{}",
) {
    val canEditNatively: Boolean
        get() = type == TYPE_TEXT || type == TYPE_IMAGE || type == TYPE_SHAPE

    fun toOverlayItem(bitmapResolver: (String) -> Bitmap? = { null }): OverlayItem? {
        if (!canEditNatively) return null
        val source = runCatching { JSONObject(sourceJson) }.getOrElse { JSONObject() }
        val shapeColor = source.optString("backgroundColor").takeUnless { it.isBlank() || it == "transparent" || it == "rgba(0, 0, 0, 0)" } ?: source.optString("fill")
        val base = source.toOverlayItemBase(memberId, content, if (type == TYPE_SHAPE) shapeColor else "")
        val image = if (type == TYPE_IMAGE && assetName.isNotBlank()) {
            bitmapResolver(assetName) ?: return null
        } else if (type == TYPE_IMAGE) {
            return null
        } else null
        val graphic = if (type == TYPE_SHAPE) {
            val kind = runCatching { GraphicKind.valueOf(graphicKind.uppercase()) }
                .getOrDefault(GraphicKind.RECT)
            GraphicStyle(
                kind = kind,
                aspect = source.optDouble("aspect", 1.0).toFloat().coerceIn(0.1f, 5f),
                fill = source.optString("fill").let { it.isBlank() || (it != "none" && it != "transparent") },
            )
        } else null
        return base.copy(
            id = memberId,
            text = content.ifBlank { if (image != null || graphic != null) OverlayItem.IMAGE_PLACEHOLDER else base.text },
            isSticker = type != TYPE_TEXT,
            image = image?.let(::OverlayImage),
            graphic = graphic,
            opacity = source.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
            cx = centerX.coerceIn(0f, 1f),
            cy = centerY.coerceIn(0f, 1f),
            scale = scale.coerceAtLeast(0.01f),
            rotation = Math.toRadians(rotationDegrees.toDouble()).toFloat(),
            size = size.coerceAtLeast(0.001f),
            visible = visible,
            locked = locked,
        )
    }

    /**
     * 把原生编辑结果合并回快照。保留 rawHtml/sourceJson 中暂未支持的样式字段，
     * 只更新原生编辑器确实拥有的内容和几何数据。
     */
    fun mergeFrom(item: OverlayItem): XingtuGroupMemberSnapshot = copy(
        // Preserve the native shape subtype when a group member is edited and saved.
        // Without this, a changed ellipse/line/etc. could return with its old graphicKind.
        graphicKind = item.graphic?.kind?.name ?: graphicKind,
        content = if (type == TYPE_TEXT) item.text else content,
        centerX = item.cx.coerceIn(0f, 1f),
        centerY = item.cy.coerceIn(0f, 1f),
        scale = item.scale.coerceAtLeast(0.01f),
        rotationDegrees = Math.toDegrees(item.rotation.toDouble()).toFloat(),
        size = item.size.coerceAtLeast(0.001f),
        visible = item.visible,
        locked = item.locked,
        sourceJson = JSONObject(sourceJson).apply {
            put("text", item.text)
            put("cx", item.cx)
            put("cy", item.cy)
            put("scale", item.scale)
            put("rotation", item.rotation)
            put("size", item.size)
            put("visible", item.visible)
            put("locked", item.locked)
            put("opacity", item.opacity)
            put("color", JSONObject().apply {
                put("r", item.color.r)
                put("g", item.color.g)
                put("b", item.color.b)
            })
            put("bold", item.bold)
            put("italic", item.italic)
            put("textAlign", when (item.align) {
                OverlayAlign.LEFT -> "left"
                OverlayAlign.RIGHT -> "right"
                OverlayAlign.CENTER -> "center"
            })
            put("letterSpacing", item.letterSpacing * optDouble("fontSize", 16.0).toFloat())
            put("lineSpacing", item.lineSpacing)
            put("vertical", item.vertical)
            put("wrap", item.wrap)
            put("strokeOn", item.strokeOn)
            put("strokeColor", colorJson(item.strokeColor))
            put("strokeWidth", item.strokeWidth)
            put("shadowOn", item.shadowOn)
            put("shadowColor", colorJson(item.shadowColor))
            put("shadowBlur", item.shadowBlur)
            put("shadowAngle", item.shadowAngle)
            put("shadowDistance", item.shadowDistance)
            put("shadowOpacity", item.shadowOpacity)
            put("boxOn", item.boxOn)
            put("boxColor", colorJson(item.boxColor))
            put("boxOpacity", item.boxOpacity)
            put("boxShape", item.boxShape.name)
            put("boxPadding", item.boxPadding)
            put("glowOn", item.glowOn)
            put("glowColor", colorJson(item.glowColor))
            put("glowSize", item.glowSize)
            put("glowStrength", item.glowStrength)
            item.graphic?.let { graphic ->
                put("graphicKind", graphic.kind.name)
                put("aspect", graphic.aspect)
                put("fill", graphic.fill)
            }
        }.toString(),
    )

    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_IMAGE = "image"
        const val TYPE_SHAPE = "shape"

        fun fromOverlayItem(item: OverlayItem, canvasWidth: Int, zIndex: Int, assetName: String = ""): XingtuGroupMemberSnapshot? {
            if (canvasWidth <= 0) return null
            val bitmap = item.bitmapOverride?.bitmap ?: item.image?.bitmap
            val isImage = bitmap != null
            val isShape = item.graphic != null
            if (isImage && assetName.isBlank()) return null
            val type = when { isShape -> TYPE_SHAPE; isImage -> TYPE_IMAGE; else -> TYPE_TEXT }
            val text = if (isShape || isImage) "" else item.text
            fun esc(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
            val color = JSONObject().apply { put("r", item.color.r); put("g", item.color.g); put("b", item.color.b) }
            val fontPx = (item.size * canvasWidth).coerceAtLeast(1f)
            val shape = item.graphic
            val raw = when {
                isImage -> {
                    val aspect = bitmap!!.width.toFloat() / bitmap.height.coerceAtLeast(1)
                    "<div data-layer-id=\"${esc(item.id)}\" style=\"width:${fontPx}px;max-width:100%;line-height:0;\"><img src=\"https://xingtu.local/assets/${esc(assetName)}\" style=\"display:block;width:100%;height:auto;margin:0;opacity:${item.opacity};\" /></div>"
                }
                isShape -> {
                    val width = fontPx
                    val height = (width * (shape?.aspect ?: 1f)).coerceAtLeast(1f)
                    val cssColor = "rgb(${(item.color.r * 255).toInt().coerceIn(0,255)},${(item.color.g * 255).toInt().coerceIn(0,255)},${(item.color.b * 255).toInt().coerceIn(0,255)})"
                    "<div data-layer-id=\"${esc(item.id)}\" data-shape=\"${shape?.kind?.name ?: "RECT"}\" style=\"width:${width}px;height:${height}px;min-height:1px;background-color:$cssColor;opacity:${item.opacity};border-radius:${if (shape?.kind == GraphicKind.ELLIPSE) "50%" else "2px"};\"></div>"
                }
                else -> "<p data-layer-id=\"${esc(item.id)}\" style=\"font-size:${fontPx}px;color:rgb(${(item.color.r * 255).toInt().coerceIn(0,255)},${(item.color.g * 255).toInt().coerceIn(0,255)},${(item.color.b * 255).toInt().coerceIn(0,255)});font-weight:${if (item.bold) 700 else 400};font-style:${if (item.italic) "italic" else "normal"};text-align:${item.align.name.lowercase()};opacity:${item.opacity};\">${esc(text)}</p>"
            }
            val source = JSONObject().apply {
                put("text", text); put("originalText", text); put("fontSize", fontPx)
                put("src", if (isImage) "https://xingtu.local/assets/$assetName" else "")
                put("aspect", if (isImage) bitmap!!.height.toFloat() / bitmap.width.coerceAtLeast(1) else shape?.aspect ?: 1f)
                put("color", color); put("opacity", item.opacity); put("bold", item.bold)
                put("originalBold", item.bold); put("italic", item.italic); put("originalItalic", item.italic)
                put("textAlign", item.align.name.lowercase()); put("originalTextAlign", item.align.name.lowercase())
                put("letterSpacing", item.letterSpacing * fontPx); put("lineSpacing", item.lineSpacing)
                put("vertical", item.vertical); put("wrap", item.wrap)
                put("strokeOn", item.strokeOn); put("strokeColor", colorJson(item.strokeColor)); put("strokeWidth", item.strokeWidth)
                put("shadowOn", item.shadowOn); put("shadowColor", colorJson(item.shadowColor))
                put("shadowBlur", item.shadowBlur); put("shadowAngle", item.shadowAngle)
                put("shadowDistance", item.shadowDistance); put("shadowOpacity", item.shadowOpacity)
                put("boxOn", item.boxOn); put("boxColor", colorJson(item.boxColor)); put("boxOpacity", item.boxOpacity)
                put("boxShape", item.boxShape.name); put("boxPadding", item.boxPadding)
                put("glowOn", item.glowOn); put("glowColor", colorJson(item.glowColor))
                put("glowSize", item.glowSize); put("glowStrength", item.glowStrength)
                put("isDecoration", false); put("groupScale", 1f); put("groupRotation", 0f)
                if (isShape) { put("backgroundColor", "rgb(${(item.color.r * 255).toInt()},${(item.color.g * 255).toInt()},${(item.color.b * 255).toInt()})"); put("aspect", shape?.aspect ?: 1f); put("fill", shape?.fill ?: true) }
            }
            return XingtuGroupMemberSnapshot(
                memberId = item.id, type = type, content = text, assetName = assetName,
                graphicKind = shape?.kind?.name ?: "", centerX = item.cx, centerY = item.cy,
                scale = item.scale, rotationDegrees = Math.toDegrees(item.rotation.toDouble()).toFloat(),
                size = item.size, visible = item.visible, locked = item.locked,
                zIndex = zIndex, rawHtml = raw, sourceJson = source.toString()
            )
        }

        fun fromJson(value: JSONObject): XingtuGroupMemberSnapshot {
            val raw = value.optString("sourceJson", "{}")
            return XingtuGroupMemberSnapshot(
                memberId = value.optString("memberId").ifBlank { value.optString("id") },
                type = value.optString("type", TYPE_TEXT).lowercase(),
                content = value.optString("content"),
                assetName = value.optString("assetName"),
                graphicKind = value.optString("graphicKind", "RECT"),
                centerX = value.optDouble("centerX", 0.5).toFloat(),
                centerY = value.optDouble("centerY", 0.5).toFloat(),
                scale = value.optDouble("scale", 1.0).toFloat(),
                rotationDegrees = value.optDouble("rotationDegrees", 0.0).toFloat(),
                size = value.optDouble("size", 0.07).toFloat(),
                visible = value.optBoolean("visible", true),
                locked = value.optBoolean("locked", false),
                zIndex = value.optInt("zIndex", 0),
                rawHtml = value.optString("rawHtml"),
                sourceJson = raw,
            )
        }

        fun parseArray(json: String): List<XingtuGroupMemberSnapshot> {
            val array = JSONArray(json)
            return buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val value = array.optJSONObject(index) ?: continue
                    val snapshot = fromJson(value)
                    if (snapshot.memberId.isNotBlank()) add(snapshot)
                }
            }
        }

        fun encodeArray(members: List<XingtuGroupMemberSnapshot>): String =
            JSONArray().apply { members.forEach { put(it.toJson()) } }.toString()

        private fun JSONObject.toOverlayItemBase(id: String, text: String, preferredColor: String = ""): OverlayItem {
            val color = optJSONObject("color")?.let {
                OverlayColor.of(it.optDouble("r", 1.0), it.optDouble("g", 1.0), it.optDouble("b", 1.0))
            } ?: parseCssColor(preferredColor.ifBlank { optString("color").ifBlank { optString("backgroundColor") } })
            val weight = optString("fontWeight", "400").toFloatOrNull() ?: 400f
            val opacity = optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f)
            return OverlayItem(
                id = id,
                text = text,
                bold = optBoolean("bold", weight >= 600f),
                italic = optBoolean("italic", optString("fontStyle") == "italic"),
                color = color,
                fontID = optString("fontID", OverlayItem.DEFAULT_FONT_ID),
                align = when (optString("textAlign").lowercase()) {
                    "left", "start" -> OverlayAlign.LEFT
                    "right", "end" -> OverlayAlign.RIGHT
                    else -> OverlayAlign.CENTER
                },
                letterSpacing = (optDouble("letterSpacing", 0.0) /
                    optDouble("fontSize", 16.0).coerceAtLeast(1.0)).toFloat(),
                lineSpacing = optDouble("lineSpacing", 0.0).toFloat(),
                vertical = optBoolean("vertical", false),
                wrap = optDouble("wrap", 0.0).toFloat(),
                strokeOn = optBoolean("strokeOn", false),
                strokeColor = optJSONObject("strokeColor")?.let { colorFromJson(it) } ?: OverlayColor.black,
                strokeWidth = optDouble("strokeWidth", 0.5).toFloat(),
                shadowOn = optBoolean("shadowOn", false),
                shadowColor = optJSONObject("shadowColor")?.let { colorFromJson(it) } ?: OverlayColor.black,
                shadowBlur = optDouble("shadowBlur", 0.35).toFloat(),
                shadowAngle = optDouble("shadowAngle", 60.0).toFloat(),
                shadowDistance = optDouble("shadowDistance", 0.25).toFloat(),
                shadowOpacity = optDouble("shadowOpacity", 0.65).toFloat(),
                boxOn = optBoolean("boxOn", false),
                boxColor = optJSONObject("boxColor")?.let { colorFromJson(it) } ?: OverlayColor.black,
                boxOpacity = optDouble("boxOpacity", 1.0).toFloat(),
                boxShape = runCatching { OverlayShape.valueOf(optString("boxShape", "ROUNDED")) }.getOrDefault(OverlayShape.ROUNDED),
                boxPadding = optDouble("boxPadding", 0.5).toFloat(),
                glowOn = optBoolean("glowOn", false),
                glowColor = optJSONObject("glowColor")?.let { colorFromJson(it) } ?: OverlayColor.of(1.0, 0.45, 0.7),
                glowSize = optDouble("glowSize", 0.5).toFloat(),
                glowStrength = optDouble("glowStrength", 0.6).toFloat(),
                opacity = opacity,
            )
        }

        private fun colorFromJson(value: JSONObject): OverlayColor =
            OverlayColor.of(value.optDouble("r", 1.0), value.optDouble("g", 1.0), value.optDouble("b", 1.0))

        private fun colorJson(value: OverlayColor): JSONObject = JSONObject().apply {
            put("r", value.r); put("g", value.g); put("b", value.b)
        }

        private fun parseCssColor(raw: String): OverlayColor {
            val value = raw.trim().lowercase()
            if (value.isBlank() || value == "transparent" || value == "inherit" || value == "initial") {
                return OverlayColor.white
            }
            val hex = Regex("^#([0-9a-f]{3}|[0-9a-f]{6})$").matchEntire(value)
            if (hex != null) {
                val digits = hex.groupValues[1].let { if (it.length == 3) it.map { c -> "$c$c" }.joinToString("") else it }
                return runCatching {
                    OverlayColor.of(
                        digits.substring(0, 2).toInt(16) / 255f,
                        digits.substring(2, 4).toInt(16) / 255f,
                        digits.substring(4, 6).toInt(16) / 255f,
                    )
                }.getOrDefault(OverlayColor.white)
            }
            val rgb = Regex("^rgba?\\(\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)(?:\\s*,\\s*[\\d.]+)?\\s*\\)$").matchEntire(value)
            if (rgb != null) {
                val channels = (1..3).map { rgb.groupValues[it].toFloatOrNull()?.div(255f) ?: 1f }
                return OverlayColor.of(channels[0], channels[1], channels[2])
            }
            return when (value) {
                "black" -> OverlayColor.black
                "white" -> OverlayColor.white
                "red" -> OverlayColor.of(1f, 0f, 0f)
                else -> OverlayColor.white
            }
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("memberId", memberId)
        put("type", type)
        put("content", content)
        put("assetName", assetName)
        put("graphicKind", graphicKind)
        put("centerX", centerX)
        put("centerY", centerY)
        put("scale", scale)
        put("rotationDegrees", rotationDegrees)
        put("size", size)
        put("visible", visible)
        put("locked", locked)
        put("zIndex", zIndex)
        put("rawHtml", rawHtml)
        put("sourceJson", sourceJson)
    }

}

fun decodeXingtuGroupImageAsset(mediaDirectory: File, assetName: String): Bitmap? {
    if (assetName.isBlank() || File(assetName).name != assetName) return null
    val file = File(mediaDirectory, assetName)
    if (!file.isFile) return null
    return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
}
