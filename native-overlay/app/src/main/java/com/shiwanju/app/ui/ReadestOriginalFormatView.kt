package com.shiwanju.app.ui

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Displays the imported HTML/XHTML source in a browser surface without passing it through the reflow parser. */
@Composable
internal fun ReadestOriginalFormatDialog(
    title: String,
    html: String,
    baseUri: String,
    backgroundColor: Color,
    contentColor: Color,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val themedHtml = remember(html, backgroundColor, contentColor) {
        val background = "#%06X".format(0xFFFFFF and backgroundColor.toArgb())
        val foreground = "#%06X".format(0xFFFFFF and contentColor.toArgb())
        html.replace(
            "<body data-readest-markdown=\"true\">",
            "<body data-readest-markdown=\"true\" style=\"background-color:$background;color:$foreground\">"
        )
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(backgroundColor)) {
            Row(
                Modifier.fillMaxWidth().height(48.dp).background(backgroundColor).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "返回转换阅读", tint = contentColor)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("原版模式", color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(title, color = contentColor.copy(alpha = .62f), fontSize = 11.sp, maxLines = 1)
                }
                Spacer(Modifier.width(40.dp))
            }
            val webView = remember(html, baseUri, backgroundColor, contentColor) {
                WebView(context).apply {
                    settings.javaScriptEnabled = false
                    settings.domStorageEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = true
                    settings.allowFileAccessFromFileURLs = false
                    settings.allowUniversalAccessFromFileURLs = false
                    webViewClient = WebViewClient()
                    setBackgroundColor(backgroundColor.toArgb())
                    loadDataWithBaseURL(baseUri, themedHtml, "text/html", "UTF-8", null)
                }
            }
            DisposableEffect(webView) {
                onDispose {
                    webView.stopLoading()
                    webView.destroy()
                }
            }
            AndroidView(factory = { webView }, modifier = Modifier.fillMaxWidth().weight(1f))
        }
    }
}


/**
 * Render Markdown with the same semantic block parser used by Readest, but
 * keep the source document's Markdown structure instead of flattening it into
 * the converted text-flow representation.
 */
internal fun renderReadestMarkdownHtml(source: String): String {
    val blocks = readestParseMarkdown(source.replace("\r\n", "\n").replace('\r', '\n').lines())
    fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
    fun inlineMarkdown(value: String): String {
        var html = escapeHtml(value)
        html = html.replace(Regex("~~(.+?)~~"), "<del>$1</del>")
        html = html.replace(Regex("\\*\\*(.+?)\\*\\*"), "<strong>$1</strong>")
        html = html.replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "<em>$1</em>")
        html = html.replace(Regex("`([^`]+)`"), "<code>$1</code>")
        html = html.replace(Regex("!?\\[([^]]+)]\\((https?://[^ )]+)\\)")) { match ->
            val label = match.groupValues[1]
            val url = match.groupValues[2]
            if (match.value.startsWith("!")) "<img src=\"$url\" alt=\"$label\">"
            else "<a href=\"$url\">$label</a>"
        }
        return html
    }

    val body = StringBuilder()
    var listTag: String? = null
    fun closeList() {
        listTag?.let { body.append("</").append(it).append(">") }
        listTag = null
    }
    blocks.forEach { block ->
        when (block.type) {
            ReadestBlockType.BULLET, ReadestBlockType.NUMBERED -> {
                val tag = if (block.type == ReadestBlockType.BULLET) "ul" else "ol"
                if (listTag != tag) {
                    closeList()
                    body.append("<").append(tag).append(">")
                    listTag = tag
                }
                body.append("<li")
                if (block.type == ReadestBlockType.NUMBERED && block.level > 0) {
                    body.append(" value=\\\"").append(block.level).append("\\\"")
                }
                body.append(" style=\\\"margin-left:")
                    .append(block.depth.coerceIn(0, 8) * 1.15f)
                    .append("em;\\\">")
                    .append(inlineMarkdown(block.text))
                    .append("</li>")
            }
            else -> {
                closeList()
                when (block.type) {
                    ReadestBlockType.HEADING -> {
                        val level = block.level.coerceIn(1, 6)
                        body.append("<h").append(level).append(">")
                            .append(inlineMarkdown(block.text))
                            .append("</h").append(level).append(">")
                    }
                    ReadestBlockType.PARAGRAPH -> body.append("<p>").append(inlineMarkdown(block.text)).append("</p>")
                    ReadestBlockType.QUOTE -> body.append("<blockquote>").append(inlineMarkdown(block.text).replace("\n", "<br>")).append("</blockquote>")
                    ReadestBlockType.CODE -> body.append("<pre><code>").append(escapeHtml(block.text)).append("</code></pre>")
                    ReadestBlockType.RULE -> body.append("<hr>")
                    ReadestBlockType.TABLE -> {
                        body.append("<div class=\"table-wrap\"><table>")
                        block.rows.forEachIndexed { rowIndex, row ->
                            body.append(if (rowIndex == 0) "<thead><tr>" else if (rowIndex == 1) "<tbody><tr>" else "<tr>")
                            row.forEach { cell ->
                                val tag = if (rowIndex == 0) "th" else "td"
                                body.append("<").append(tag).append(">").append(inlineMarkdown(cell)).append("</").append(tag).append(">")
                            }
                            body.append("</tr>")
                            if (rowIndex == 0) body.append("</thead>")
                        }
                        if (block.rows.size > 1) body.append("</tbody>")
                        body.append("</table></div>")
                    }
                    ReadestBlockType.IMAGE -> {
                        val src = block.imagePath.orEmpty()
                        if (src.isNotBlank()) body.append("<figure><img src=\"")
                            .append(escapeHtml(src)).append("\" alt=\"")
                            .append(escapeHtml(block.text)).append("\"></figure>")
                    }
                    else -> Unit
                }
            }
        }
    }
    closeList()
    return """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<style>
:root{color-scheme:light dark}*{box-sizing:border-box}body{margin:0;padding:22px 20px 40px;font-family:system-ui,-apple-system,"Noto Sans CJK SC",sans-serif;font-size:16px;line-height:1.8;color:#252525;background:#fff;overflow-wrap:anywhere}
h1,h2,h3,h4,h5,h6{line-height:1.35;margin:1.5em 0 .65em;font-weight:700}h1{font-size:1.8em}h2{font-size:1.55em}h3{font-size:1.3em}p{margin:.75em 0}ul,ol{padding-left:1.6em}li{padding:.15em 0}blockquote{margin:1em 0;padding:.15em 1em;border-left:3px solid #999;color:#666}pre{white-space:pre-wrap;overflow-wrap:anywhere;padding:14px;border-radius:8px;background:#f2f2f2}code{font-family:monospace;background:#eee;padding:.1em .25em;border-radius:3px}pre code{background:transparent;padding:0}.table-wrap{overflow-x:auto}table{border-collapse:collapse;width:100%;margin:1em 0}th,td{border:1px solid #ccc;padding:8px;text-align:left}img{max-width:100%;height:auto}hr{border:0;border-top:1px solid #bbb;margin:1.5em 0}a{color:#3976c6}
@media(prefers-color-scheme:dark){body{background:#151515;color:#e8e8e8}blockquote{color:#bbb;border-color:#777}pre{background:#292929}code{background:#333}th,td{border-color:#555}hr{border-color:#555}a{color:#8ab4f8}}
</style></head><body data-readest-markdown="true">$body</body></html>"""
}
