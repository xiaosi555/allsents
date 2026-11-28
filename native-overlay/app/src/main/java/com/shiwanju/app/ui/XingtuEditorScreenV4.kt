package com.shiwanju.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class XingtuV4ObjectKind { NONE, TEXT, IMAGE }

private val xingtuV4TextTools = listOf(
    "编辑", "字体", "样式", "排版", "透明度", "存为模板", "顺序",
    "对齐", "创建副本", "复制", "复制样式", "粘贴", "多选", "锁定"
)

private val xingtuV4ImageTools = listOf(
    "替换", "裁剪", "调色", "透明度", "边框", "圆角", "阴影",
    "翻转", "对齐", "复制", "复制样式", "粘贴", "设为背景图"
)

/**
 * 醒图 4.0 第一阶段：独立框架。
 *
 * This screen intentionally contains no editor commands, persistence, WebView bridge,
 * image picker, crop/color implementation, or legacy editor state.
 */
@Composable
fun XingtuEditorScreenV4(vm: AppViewModel, onBack: () -> Unit) {
    var activePrimary by remember { mutableStateOf("画布") }
    var panelVisible by remember { mutableStateOf(false) }
    var selectedObject by remember { mutableStateOf(XingtuV4ObjectKind.NONE) }
    var selectedToolName by remember { mutableStateOf("") }

    BackHandler(enabled = true) {
        when {
            panelVisible -> panelVisible = false
            selectedObject != XingtuV4ObjectKind.NONE -> {
                selectedObject = XingtuV4ObjectKind.NONE
                selectedToolName = ""
            }
            else -> onBack()
        }
    }

    val pageBg = AppColors.Bg
    val panelBg = AppColors.Panel
    val primary = AppColors.Theme
    val ink = AppColors.TextMain
    val muted = AppColors.TextDim

    Column(
        Modifier.fillMaxSize().background(pageBg)
    ) {
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("返回", color = ink, fontSize = 14.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text("醒图 4.0", color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("框架预览", color = muted, fontSize = 11.sp)
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFE9EAEC))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(3.dp))
                        .background(Color.White).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                            .then(
                                if (selectedObject == XingtuV4ObjectKind.TEXT)
                                    Modifier.border(1.5.dp, primary, RoundedCornerShape(4.dp))
                                else Modifier
                            )
                            .clickable {
                                selectedObject = if (selectedObject == XingtuV4ObjectKind.TEXT) XingtuV4ObjectKind.NONE else XingtuV4ObjectKind.TEXT
                                panelVisible = false
                                selectedToolName = ""
                            }
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("文字对象预览", color = Color(0xFF25282B), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("点击此区域，查看文字功能名称导航栏", color = Color(0xFF777D83), fontSize = 12.sp)
                        }
                    }

                    Box(
                        Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFF0F1F2))
                            .then(
                                if (selectedObject == XingtuV4ObjectKind.IMAGE)
                                    Modifier.border(1.5.dp, primary, RoundedCornerShape(4.dp))
                                else Modifier
                            )
                            .clickable {
                                selectedObject = if (selectedObject == XingtuV4ObjectKind.IMAGE) XingtuV4ObjectKind.NONE else XingtuV4ObjectKind.IMAGE
                                panelVisible = false
                                selectedToolName = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("图片对象预览", color = Color(0xFF60676D), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("点击此区域，查看图片功能名称导航栏", color = Color(0xFF8A9095), fontSize = 11.sp)
                        }
                    }
                }
                Text("画布区域", color = Color(0xFF7D8388), fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }

        if (panelVisible) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 350.dp)
                    .background(panelBg)
                    .border(width = 0.5.dp, color = AppColors.Line)
            ) {
                Row(
                    Modifier.fillMaxWidth().height(42.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$activePrimary 面板", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { panelVisible = false }) {
                        Text("收起", color = primary, fontSize = 12.sp)
                    }
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(AppColors.Field),
                    contentAlignment = Alignment.Center
                ) {
                    Text("二级面板容器（第一阶段暂不放置具体工具）", color = muted, fontSize = 11.sp)
                }
            }
        }

        if (selectedObject != XingtuV4ObjectKind.NONE) {
            val tools = if (selectedObject == XingtuV4ObjectKind.TEXT) xingtuV4TextTools else xingtuV4ImageTools
            Row(
                Modifier.fillMaxWidth().height(68.dp).background(Color(0xFF17191B))
                    .horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tools.forEach { label ->
                    Column(
                        Modifier.widthIn(min = 58.dp).fillMaxHeight()
                            .clickable { selectedToolName = label }
                            .padding(horizontal = 7.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            label,
                            color = if (selectedToolName == label) Color(0xFF8AB8FF) else Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(58.dp).background(panelBg)
                    .border(width = 0.5.dp, color = AppColors.Line)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("画布", "文字", "图片").forEach { label ->
                    TextButton(
                        onClick = {
                            activePrimary = label
                            panelVisible = label != "画布"
                        }
                    ) {
                        Text(
                            label,
                            color = if (activePrimary == label) primary else muted,
                            fontSize = 14.sp,
                            fontWeight = if (activePrimary == label) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
