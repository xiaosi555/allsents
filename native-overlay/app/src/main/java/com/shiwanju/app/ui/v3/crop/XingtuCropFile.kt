package com.shiwanju.app.ui.v3.crop

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/** Decode with a bounded working set, apply crop transforms, and write a new output file. */
fun applyXingtuCropFile(source: File, target: File, params: XingtuCropParams, png: Boolean): Pair<Int, Int> {
    require(source.isFile) { "原图片文件不存在" }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(source.absolutePath, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法读取图片尺寸" }
    val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
    require(pixels <= 80_000_000L) { "图片分辨率过高（超过8000万像素），请先压缩后再裁剪" }
    var sample = 1
    while ((bounds.outWidth / sample).toLong() * (bounds.outHeight / sample).toLong() > 20_000_000L) sample *= 2
    val sourceBitmap = BitmapFactory.decodeFile(source.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
        ?: error("图片解码失败")
    var result: Bitmap? = null
    try {
        result = params.apply(sourceBitmap)
        target.outputStream().use { output ->
            val ok = if (png) result.compress(Bitmap.CompressFormat.PNG, 100, output)
                else result.compress(Bitmap.CompressFormat.JPEG, 94, output)
            check(ok) { "裁剪图片写入失败" }
        }
        return result.width to result.height
    } finally {
        if (result !== sourceBitmap) result?.recycle()
        if (!sourceBitmap.isRecycled) sourceBitmap.recycle()
    }
}
