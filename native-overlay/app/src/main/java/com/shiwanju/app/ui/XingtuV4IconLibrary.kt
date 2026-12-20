package com.shiwanju.app.ui

// Xingtu 4.0 dock icon definitions.

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 拾万句 · 线性图标库
 * 统一规范：24×24 画板、1.5dp 描边、圆角端点与转角、单色线框。
 * 新增图标时，在 XingtuV4IconCatalog 中登记名称、英文标识和分类，
 * 并在 XingtuV4DockIcon 的 when 分支中补充对应绘制。
 */
data class XingtuV4IconEntry(
    val name: String,
    val key: String,
    val group: String,
    val description: String = ""
)

object XingtuV4IconCatalog {
    val groups = listOf(
        "导航与全局" to listOf(
            XingtuV4IconEntry("排版","typeset","导航与全局","排版页入口"),
            XingtuV4IconEntry("编辑","edit","导航与全局","编辑与修改"),
            XingtuV4IconEntry("我的","me","导航与全局","个人配置"),
            XingtuV4IconEntry("更多","more","导航与全局","展开更多操作"),
            XingtuV4IconEntry("返回","back","导航与全局","返回上一级"),
            XingtuV4IconEntry("关闭","close","导航与全局","关闭面板"),
            XingtuV4IconEntry("搜索","search","导航与全局","搜索内容"),
            XingtuV4IconEntry("设置","settings","导航与全局","编辑设置")
        ),
        "操作" to listOf(
            XingtuV4IconEntry("复制","copy","操作"), XingtuV4IconEntry("随机","shuffle","操作"),
            XingtuV4IconEntry("切换","swap","操作"), XingtuV4IconEntry("刷新","refresh","操作"),
            XingtuV4IconEntry("添加","add","操作"), XingtuV4IconEntry("删除","delete","操作"),
            XingtuV4IconEntry("确认","check","操作"), XingtuV4IconEntry("预览","preview","操作"),
            XingtuV4IconEntry("导出","export","操作"), XingtuV4IconEntry("导入","import","操作")
        ),
        "悬浮窗与排版调整" to listOf(
            XingtuV4IconEntry("悬浮窗","overlay","悬浮窗与排版调整"), XingtuV4IconEntry("拖动","move","悬浮窗与排版调整"),
            XingtuV4IconEntry("缩放","resize","悬浮窗与排版调整"), XingtuV4IconEntry("边距","margin","悬浮窗与排版调整"),
            XingtuV4IconEntry("空行","spacing","悬浮窗与排版调整")
        ),
        "内容与素材" to listOf(
            XingtuV4IconEntry("公众号账号","account","内容与素材"), XingtuV4IconEntry("文案","text","内容与素材"),
            XingtuV4IconEntry("版式","layout","内容与素材"), XingtuV4IconEntry("配图","image","内容与素材"),
            XingtuV4IconEntry("emoji","emoji","内容与素材"), XingtuV4IconEntry("动图","gif","内容与素材"),
            XingtuV4IconEntry("往期","history","内容与素材"), XingtuV4IconEntry("标题","title","内容与素材"),
            XingtuV4IconEntry("朋友圈版","moments","内容与素材"), XingtuV4IconEntry("卡片版","card","内容与素材"),
            XingtuV4IconEntry("抖音版","douyin","内容与素材")
        ),
        "数据与状态" to listOf(
            XingtuV4IconEntry("备份","backup","数据与状态"), XingtuV4IconEntry("JSON","json","数据与状态"),
            XingtuV4IconEntry("本地保存","local","数据与状态"), XingtuV4IconEntry("成功","success","数据与状态"),
            XingtuV4IconEntry("警告","warning","数据与状态"), XingtuV4IconEntry("提示","info","数据与状态")
        ),
        "醒图4编辑工具" to listOf(
            XingtuV4IconEntry("文字","text-tool","醒图4编辑工具"), XingtuV4IconEntry("图片","image-tool","醒图4编辑工具"),
            XingtuV4IconEntry("图层","layers","醒图4编辑工具"), XingtuV4IconEntry("图文收藏","favorites","醒图4编辑工具"),
            XingtuV4IconEntry("画布","canvas","醒图4编辑工具"), XingtuV4IconEntry("背景","background","醒图4编辑工具"),
            XingtuV4IconEntry("字体","font","醒图4编辑工具"), XingtuV4IconEntry("样式","style","醒图4编辑工具"),
            XingtuV4IconEntry("排版","format","醒图4编辑工具"), XingtuV4IconEntry("透明度","opacity","醒图4编辑工具"),
            XingtuV4IconEntry("裁剪","crop","醒图4编辑工具"), XingtuV4IconEntry("调色","color-adjust","醒图4编辑工具"),
            XingtuV4IconEntry("装饰","decoration","醒图4编辑工具"), XingtuV4IconEntry("边框","border","醒图4编辑工具"),
            XingtuV4IconEntry("圆角","corner","醒图4编辑工具"), XingtuV4IconEntry("阴影","shadow","醒图4编辑工具"),
            XingtuV4IconEntry("对齐","align","醒图4编辑工具"), XingtuV4IconEntry("顺序","order","醒图4编辑工具"),
            XingtuV4IconEntry("锁定","lock","醒图4编辑工具"), XingtuV4IconEntry("解锁","unlock","醒图4编辑工具"),
            XingtuV4IconEntry("撤销","undo","醒图4编辑工具"), XingtuV4IconEntry("重做","redo","醒图4编辑工具"),
            XingtuV4IconEntry("尺寸","size","醒图4编辑工具"), XingtuV4IconEntry("颜色","palette","醒图4编辑工具"),
            XingtuV4IconEntry("组件","components","醒图4编辑工具"), XingtuV4IconEntry("列表","list","醒图4编辑工具"),
            XingtuV4IconEntry("显示","visible","醒图4编辑工具"), XingtuV4IconEntry("隐藏","hidden","醒图4编辑工具")
        )
    )
}

internal fun xingtuV4IconForLabel(label: String): String = when (label) {
    "Aa", "编辑" -> "文字编辑"
    "字体" -> "字体"
    "样式" -> "样式"
    "排版" -> "排版"
    "透明度" -> "透明度"
    "删除", "删除多选", "移除", "移除图片" -> "删除"
    "替换" -> "替换"
    "图片" -> "图片"
    "调色" -> "调色"
    "裁剪" -> "裁剪"
    "调整" -> "调整"
    "装饰" -> "装饰"
    "导出" -> "导出"
    "上移", "前插空行" -> "上移"
    "下移", "后插空行" -> "下移"
    "复制", "创建副本" -> "复制"
    "粘贴", "应用格式", "完成", "确认" -> "确认"
    "格式刷" -> "格式刷"
    "全选" -> "全选"
    "收藏", "图文收藏" -> "收藏"
    "显示" -> "显示"
    "隐藏" -> "隐藏"
    "锁定" -> "锁定"
    "解锁" -> "解锁"
    "对齐", "左对齐", "居中", "右对齐" -> "对齐"
    "圆角" -> "圆角"
    "边框" -> "边框"
    "阴影" -> "阴影"
    "背景", "背景图片" -> "背景"
    "画布" -> "画布"
    "收起", "关闭" -> "关闭"
    "添加", "添加图片" -> "添加"
    "重置", "恢复默认" -> "刷新"
    "原始", "95％", "全宽", "尺寸", "大小" -> "尺寸"
    "颜色", "画布颜色", "背景颜色" -> "颜色"
    "搜索" -> "搜索"
    else -> "编辑"
}

@Composable
internal fun XingtuV4DockIcon(kind: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        val stroke = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, Offset(w*x1,h*y1), Offset(w*x2,h*y2), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        fun rect(x: Float, y: Float, rw: Float, rh: Float, r: Float = .08f) =
            drawRoundRect(tint, Offset(w*x,h*y), Size(w*rw,h*rh), androidx.compose.ui.geometry.CornerRadius(w*r), style = stroke)
        fun path(vararg p: Float) {
            val shape = androidx.compose.ui.graphics.Path()
            if (p.size >= 4) {
                shape.moveTo(w*p[0],h*p[1])
                var i=2
                while(i+1<p.size){shape.lineTo(w*p[i],h*p[i+1]);i+=2}
                drawPath(shape,tint,style=stroke)
            }
        }
        when (kind) {
            "文字编辑" -> { path(.18f,.78f,.18f,.22f,.58f,.22f,.72f,.30f,.72f,.42f,.58f,.50f,.18f,.50f); line(.18f,.64f,.52f,.64f); path(.56f,.82f,.84f,.54f,.90f,.60f,.62f,.88f,.52f,.90f,.56f,.82f) }
            "样式" -> { line(.18f,.24f,.82f,.24f); line(.18f,.50f,.82f,.50f); line(.18f,.76f,.82f,.76f); drawCircle(tint,w*.085f,Offset(w*.38f,h*.24f),style=stroke); drawCircle(tint,w*.085f,Offset(w*.66f,h*.50f),style=stroke); drawCircle(tint,w*.085f,Offset(w*.44f,h*.76f),style=stroke) }
            "排版" -> { line(.20f,.20f,.80f,.20f); line(.20f,.38f,.68f,.38f); line(.20f,.56f,.80f,.56f); line(.20f,.74f,.58f,.74f); line(.12f,.14f,.12f,.82f) }
            "替换" -> { path(.18f,.34f,.34f,.18f,.50f,.34f); line(.34f,.18f,.34f,.58f); path(.82f,.66f,.66f,.82f,.50f,.66f); line(.66f,.82f,.66f,.42f) }
            "调整" -> { line(.16f,.24f,.84f,.24f); line(.16f,.50f,.84f,.50f); line(.16f,.76f,.84f,.76f); drawCircle(tint,w*.085f,Offset(w*.38f,h*.24f),style=stroke); drawCircle(tint,w*.085f,Offset(w*.66f,h*.50f),style=stroke); drawCircle(tint,w*.085f,Offset(w*.46f,h*.76f),style=stroke) }
            "格式刷" -> { path(.18f,.68f,.48f,.38f,.70f,.60f,.40f,.88f,.18f,.68f); path(.48f,.38f,.62f,.24f,.82f,.44f,.70f,.60f); line(.14f,.88f,.58f,.88f) }
            "全选" -> { rect(.18f,.18f,.64f,.64f,.06f); path(.30f,.50f,.44f,.64f,.72f,.34f) }
            "上移" -> { line(.50f,.84f,.50f,.20f); path(.28f,.42f,.50f,.18f,.72f,.42f); line(.22f,.84f,.78f,.84f) }
            "下移" -> { line(.50f,.16f,.50f,.80f); path(.28f,.58f,.50f,.82f,.72f,.58f); line(.22f,.16f,.78f,.16f) }
            "画布" -> { rect(.12f,.12f,.76f,.76f,.08f); rect(.25f,.25f,.50f,.50f,.04f); line(.12f,.50f,.25f,.50f); line(.75f,.50f,.88f,.50f); line(.50f,.12f,.50f,.25f); line(.50f,.75f,.50f,.88f) }
            "文字","字体","标题" -> { path(.16f,.28f,.16f,.18f,.84f,.18f,.84f,.28f); line(.50f,.18f,.50f,.78f); line(.34f,.78f,.66f,.78f); line(.72f,.62f,.88f,.62f); line(.80f,.54f,.80f,.70f) }
            "图片","相册" -> { rect(.14f,.18f,.72f,.64f,.08f); drawCircle(tint,w*.065f,Offset(w*.68f,h*.36f),style=stroke); path(.22f,.72f,.40f,.50f,.53f,.62f,.66f,.45f,.82f,.72f); line(.14f,.82f,.86f,.82f); line(.22f,.18f,.22f,.10f); line(.22f,.10f,.40f,.10f) }
            "图层","层级" -> { path(.50f,.12f,.84f,.30f,.50f,.48f,.16f,.30f,.50f,.12f); path(.16f,.46f,.50f,.64f,.84f,.46f); path(.16f,.62f,.50f,.82f,.84f,.62f) }
            "图文收藏","收藏" -> { path(.24f,.14f,.76f,.14f,.76f,.88f,.50f,.70f,.24f,.88f,.24f,.14f); path(.50f,.28f,.56f,.41f,.70f,.42f,.59f,.51f,.62f,.65f,.50f,.57f,.38f,.65f,.41f,.51f,.30f,.42f,.44f,.41f,.50f,.28f) }
            "返回","后退" -> path(.62f,.16f,.30f,.50f,.62f,.84f)
            "撤销" -> { path(.38f,.25f,.16f,.25f,.16f,.48f); path(.16f,.25f,.48f,.25f,.68f,.32f,.80f,.52f,.76f,.72f,.60f,.82f) }
            "重做" -> { path(.62f,.25f,.84f,.25f,.84f,.48f); path(.84f,.25f,.52f,.25f,.32f,.32f,.20f,.52f,.24f,.72f,.40f,.82f) }
            "编辑" -> { path(.18f,.72f,.22f,.52f,.65f,.09f,.86f,.30f,.43f,.73f,.18f,.78f); line(.58f,.17f,.80f,.39f) }
            "关闭" -> { line(.22f,.22f,.78f,.78f); line(.78f,.22f,.22f,.78f) }
            "删除" -> { path(.18f,.28f,.82f,.28f); path(.34f,.20f,.34f,.12f,.66f,.12f,.66f,.20f); path(.28f,.30f,.32f,.84f,.68f,.84f,.72f,.30f); line(.43f,.40f,.43f,.72f); line(.57f,.40f,.57f,.72f) }
            "添加","新增" -> { line(.5f,.16f,.5f,.84f); line(.16f,.5f,.84f,.5f) }
            "复制" -> { rect(.28f,.28f,.58f,.58f); path(.18f,.62f,.12f,.62f,.12f,.12f,.62f,.12f,.62f,.18f) }
            "随机" -> { path(.16f,.28f,.36f,.28f,.64f,.72f,.84f,.72f); path(.66f,.54f,.84f,.72f,.66f,.88f); path(.16f,.72f,.36f,.72f,.64f,.28f,.84f,.28f); path(.66f,.12f,.84f,.28f,.66f,.46f) }
            "切换" -> { path(.16f,.34f,.82f,.34f,.66f,.18f); path(.84f,.66f,.18f,.66f,.34f,.82f) }
            "刷新" -> { path(.78f,.34f,.76f,.18f,.58f,.12f,.34f,.16f,.18f,.34f,.16f,.58f,.28f,.76f,.5f,.82f,.72f,.72f,.82f,.56f); path(.78f,.14f,.78f,.36f,.56f,.36f) }
            "确认","成功" -> path(.16f,.52f,.40f,.76f,.84f,.24f)
            "预览","显示" -> { path(.10f,.5f,.28f,.28f,.5f,.20f,.72f,.28f,.90f,.5f,.72f,.72f,.5f,.80f,.28f,.72f,.10f,.5f); drawCircle(tint,w*.10f,Offset(w*.5f,h*.5f),style=stroke) }
            "隐藏" -> { path(.12f,.5f,.30f,.30f,.50f,.24f,.70f,.30f,.88f,.5f); line(.18f,.18f,.82f,.82f) }
            "搜索" -> { drawCircle(tint,w*.25f,Offset(w*.42f,h*.42f),style=stroke); line(.60f,.60f,.86f,.86f) }
            "设置","调节" -> { line(.16f,.30f,.84f,.30f); line(.16f,.70f,.84f,.70f); drawCircle(tint,w*.10f,Offset(w*.38f,h*.30f),style=stroke); drawCircle(tint,w*.10f,Offset(w*.66f,h*.70f),style=stroke) }
            "导出" -> { path(.50f,.12f,.50f,.62f,.30f,.42f); path(.50f,.62f,.70f,.42f); path(.18f,.62f,.18f,.86f,.82f,.86f,.82f,.62f) }
            "导入" -> { path(.50f,.82f,.50f,.32f,.30f,.52f); path(.50f,.32f,.70f,.52f); path(.18f,.38f,.18f,.14f,.82f,.14f,.82f,.38f) }
            "锁定" -> { rect(.20f,.42f,.60f,.44f); path(.32f,.42f,.32f,.28f,.40f,.16f,.60f,.16f,.68f,.28f,.68f,.42f) }
            "解锁" -> { rect(.20f,.42f,.60f,.44f); path(.32f,.42f,.32f,.28f,.40f,.16f,.58f,.16f) }
            "对齐" -> { line(.5f,.12f,.5f,.88f); line(.18f,.28f,.42f,.28f); line(.58f,.48f,.82f,.48f); line(.18f,.70f,.42f,.70f) }
            "顺序" -> { line(.18f,.22f,.82f,.22f); line(.18f,.50f,.68f,.50f); line(.18f,.78f,.52f,.78f); path(.68f,.40f,.82f,.50f,.68f,.60f) }
            "透明度" -> { rect(.14f,.14f,.72f,.72f,.06f); line(.14f,.50f,.86f,.50f); line(.50f,.14f,.50f,.86f) }
            "颜色","调色" -> { drawCircle(tint,w*.34f,Offset(w*.48f,h*.48f),style=stroke); drawCircle(tint,w*.06f,Offset(w*.36f,h*.34f),style=stroke); drawCircle(tint,w*.06f,Offset(w*.60f,h*.34f),style=stroke); drawCircle(tint,w*.06f,Offset(w*.38f,h*.60f),style=stroke) }
            "裁剪" -> { path(.18f,.38f,.18f,.18f,.38f,.18f); path(.62f,.18f,.82f,.18f,.82f,.38f); path(.18f,.62f,.18f,.82f,.38f,.82f); path(.62f,.82f,.82f,.82f,.82f,.62f) }
            "装饰" -> { path(.50f,.10f,.59f,.38f,.88f,.48f,.59f,.58f,.50f,.88f,.41f,.58f,.12f,.48f,.41f,.38f,.50f,.10f); drawCircle(tint,w*.055f,Offset(w*.78f,h*.22f),style=stroke); line(.18f,.18f,.18f,.30f); line(.12f,.24f,.24f,.24f) }
            "边框" -> rect(.12f,.12f,.76f,.76f,.05f)
            "圆角" -> { path(.18f,.82f,.18f,.38f,.38f,.18f,.82f,.18f); path(.18f,.82f,.82f,.82f,.82f,.18f) }
            "阴影" -> { rect(.12f,.12f,.62f,.62f); path(.28f,.28f,.88f,.28f,.88f,.88f,.28f,.88f) }
            "背景" -> { rect(.12f,.12f,.76f,.76f); path(.20f,.70f,.40f,.48f,.54f,.60f,.70f,.42f,.82f,.70f) }
            "尺寸","缩放" -> { path(.16f,.38f,.16f,.16f,.38f,.16f); path(.62f,.16f,.84f,.16f,.84f,.38f); path(.16f,.62f,.16f,.84f,.38f,.84f); path(.62f,.84f,.84f,.84f,.84f,.62f) }
            "移动","拖动" -> { path(.50f,.08f,.50f,.92f); path(.34f,.24f,.50f,.08f,.66f,.24f); path(.34f,.76f,.50f,.92f,.66f,.76f); path(.08f,.50f,.92f,.50f); path(.24f,.34f,.08f,.50f,.24f,.66f); path(.76f,.34f,.92f,.50f,.76f,.66f) }
            "间距","空行" -> { line(.18f,.28f,.82f,.28f); line(.18f,.72f,.82f,.72f); path(.50f,.08f,.38f,.20f,.50f,.32f); path(.50f,.68f,.62f,.80f,.50f,.92f) }
            "收藏" -> { path(.50f,.12f,.82f,.28f,.76f,.86f,.50f,.68f,.24f,.86f,.18f,.28f,.50f,.12f) }
            "组件" -> { rect(.12f,.12f,.32f,.32f); rect(.56f,.12f,.32f,.32f); rect(.12f,.56f,.32f,.32f); rect(.56f,.56f,.32f,.32f) }
            "列表" -> { line(.36f,.24f,.84f,.24f); line(.36f,.50f,.84f,.50f); line(.36f,.76f,.84f,.76f); drawCircle(tint,w*.045f,Offset(w*.18f,h*.24f)); drawCircle(tint,w*.045f,Offset(w*.18f,h*.50f)); drawCircle(tint,w*.045f,Offset(w*.18f,h*.76f)) }
            "排版" -> { line(.22f,.20f,.78f,.20f); line(.22f,.38f,.78f,.38f); line(.22f,.56f,.62f,.56f); line(.22f,.74f,.70f,.74f) }
            "更多" -> { drawCircle(tint,w*.055f,Offset(w*.20f,h*.5f)); drawCircle(tint,w*.055f,Offset(w*.50f,h*.5f)); drawCircle(tint,w*.055f,Offset(w*.80f,h*.5f)) }
            "我的","公众号账号" -> { drawCircle(tint,w*.16f,Offset(w*.5f,h*.30f),style=stroke); path(.18f,.86f,.18f,.76f,.28f,.62f,.50f,.58f,.72f,.62f,.82f,.76f,.82f,.86f) }
            "悬浮窗" -> { rect(.12f,.18f,.62f,.62f); rect(.30f,.34f,.58f,.50f) }
            "边距" -> { path(.18f,.38f,.18f,.18f,.38f,.18f); path(.62f,.18f,.82f,.18f,.82f,.38f); path(.18f,.62f,.18f,.82f,.38f,.82f); path(.62f,.82f,.82f,.82f,.82f,.62f); line(.5f,.28f,.5f,.72f) }
            "文案" -> { line(.18f,.22f,.82f,.22f); line(.18f,.42f,.82f,.42f); line(.18f,.62f,.68f,.62f); line(.18f,.82f,.74f,.82f) }
            "版式" -> { rect(.12f,.14f,.76f,.72f); line(.12f,.40f,.88f,.40f); line(.48f,.40f,.48f,.86f) }
            "emoji" -> { drawCircle(tint,w*.36f,Offset(w*.5f,h*.5f),style=stroke); drawCircle(tint,w*.035f,Offset(w*.38f,h*.42f)); drawCircle(tint,w*.035f,Offset(w*.62f,h*.42f)); path(.34f,.60f,.42f,.68f,.58f,.68f,.66f,.60f) }
            "动图" -> { rect(.12f,.18f,.76f,.64f); path(.44f,.34f,.44f,.66f,.68f,.50f,.44f,.34f) }
            "往期","历史" -> { drawCircle(tint,w*.36f,Offset(w*.5f,h*.5f),style=stroke); path(.50f,.27f,.50f,.50f,.68f,.60f); path(.18f,.30f,.18f,.12f,.36f,.12f) }
            "朋友圈版" -> { drawCircle(tint,w*.36f,Offset(w*.5f,h*.5f),style=stroke); drawCircle(tint,w*.13f,Offset(w*.5f,h*.5f),style=stroke) }
            "卡片版" -> { rect(.14f,.12f,.72f,.76f,.08f); line(.14f,.36f,.86f,.36f); line(.25f,.52f,.75f,.52f); line(.25f,.68f,.62f,.68f) }
            "抖音版" -> { path(.58f,.16f,.58f,.66f,.52f,.78f,.38f,.82f,.26f,.74f,.26f,.62f,.38f,.54f,.50f,.58f); path(.58f,.16f,.72f,.30f,.84f,.34f) }
            "备份" -> { rect(.16f,.20f,.68f,.68f,.08f); path(.30f,.42f,.30f,.32f,.42f,.24f,.62f,.24f,.74f,.32f); path(.66f,.24f,.74f,.32f,.66f,.40f) }
            "JSON" -> { path(.38f,.18f,.24f,.18f,.24f,.82f,.38f,.82f); path(.62f,.18f,.76f,.18f,.76f,.82f,.62f,.82f) }
            "本地保存" -> { rect(.24f,.10f,.52f,.80f,.08f); line(.38f,.24f,.62f,.24f); line(.40f,.76f,.60f,.76f) }
            "警告" -> { path(.50f,.12f,.90f,.84f,.10f,.84f,.50f,.12f); line(.50f,.38f,.50f,.60f); drawCircle(tint,w*.035f,Offset(w*.5f,h*.72f)) }
            "提示" -> { drawCircle(tint,w*.38f,Offset(w*.5f,h*.5f),style=stroke); line(.50f,.44f,.50f,.68f); drawCircle(tint,w*.035f,Offset(w*.5f,h*.30f)) }
            else -> { rect(.14f,.14f,.72f,.72f,.08f); line(.28f,.5f,.72f,.5f) }
        }
    }
}

@Composable
fun XingtuV4IconLibraryScreen(onBack: () -> Unit = {}) {
    val ink = AppColors.MyText
    val muted = AppColors.MyDim
    val line = AppColors.MyLine
    Column(
        Modifier.fillMaxSize().background(AppColors.MyBg).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Text("拾万句 · 线性图标全集", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("统一线性图标规范 · 24 × 24 · 1.5px 线宽 · 圆角端点 · 单色描边 · 可持续扩充", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        Text("画板 24 × 24     线宽 1.5     端点圆角     留白内缩 3     颜色跟随文字色", color = ink, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        Text("选中态使用主题色，线宽保持不变；所有图标使用同一绘制组件。", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(24.dp))
        XingtuV4IconCatalog.groups.forEach { (group, entries) ->
            Text("$group（${entries.size}）", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            entries.chunked(4).forEach { rowItems ->
                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowItems.forEach { item ->
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).padding(vertical = 8.dp, horizontal = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            XingtuV4DockIcon(item.name, ink, Modifier.size(23.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(item.key, color = muted, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                    }
                    repeat(4-rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            }
            Spacer(Modifier.height(22.dp))
        }
        Text("新增图标流程：先在目录中登记名称与英文 key，再在绘制器中添加独立图形，最后将功能标签映射到对应图标。", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = onBack) { Text("返回", color = ink) }
    }
}
