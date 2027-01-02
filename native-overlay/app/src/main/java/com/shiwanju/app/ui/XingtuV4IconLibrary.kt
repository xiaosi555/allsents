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
            XingtuV4IconEntry("文字","letter-t","醒图4编辑工具"), XingtuV4IconEntry("图片","image","醒图4编辑工具"),
            XingtuV4IconEntry("图层","layers","醒图4编辑工具"), XingtuV4IconEntry("图文收藏","favorites","醒图4编辑工具"),
            XingtuV4IconEntry("画布","canvas","醒图4编辑工具"), XingtuV4IconEntry("背景","background","醒图4编辑工具"),
            XingtuV4IconEntry("字体","type","醒图4编辑工具"), XingtuV4IconEntry("字形","bold","醒图4编辑工具"), XingtuV4IconEntry("样式","shapes","醒图4编辑工具"),
            XingtuV4IconEntry("排版","format","醒图4编辑工具"), XingtuV4IconEntry("透明度","opacity","醒图4编辑工具"),
            XingtuV4IconEntry("裁剪","crop","醒图4编辑工具"), XingtuV4IconEntry("调色","contrast","醒图4编辑工具"),
            XingtuV4IconEntry("装饰","shapes","醒图4编辑工具"), XingtuV4IconEntry("边框","outline","醒图4编辑工具"),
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
    // Layer panel categories
    "内容" -> "Layers"
    "顺序" -> "ArrowUpDown"
    "样式" -> "Paintbrush"
    "操作" -> "Copy"
    "管理", "图层管理" -> "ListChecks"
    "编辑", "图层编辑" -> "Pencil"
    "删除" -> "Trash2"

    // Layer ordering
    "上移", "前移" -> "ArrowUp"
    "下移", "后移" -> "ArrowDown"
    "置顶" -> "ArrowUpToLine"
    "置底" -> "ArrowDownToLine"
    "前插空行" -> "ListPlus"
    "后插空行" -> "ListMinus"

    // Layer style
    "复制样式", "粘贴样式" -> "Paintbrush"
    "应用样式", "应用格式" -> "Check"
    "完成", "确认" -> "Check"
    "收藏", "取消收藏", "图文收藏" -> "Star"

    // Layer operations and selection
    "复制", "复制图层" -> "Copy"
    "粘贴", "粘贴图层" -> "Clipboard"
    "创建副本" -> "Duplicate"
    "全选" -> "CheckSquare"
    "取消全选" -> "SquareMinus"
    "多选" -> "ListChecks"
    "取消多选" -> "ListX"
    "取消选择", "取消选中" -> "Close"
    "选择图层" -> "CheckSquare"

    // Layer management
    "显示", "显示图层" -> "Eye"
    "隐藏", "隐藏图层" -> "EyeOff"
    "锁定", "锁定图层" -> "Lock"
    "解锁", "解锁图层" -> "LockOpen"
    "删除图层", "删除多选", "移除", "移除图片" -> "Trash2"

    // Editor navigation and tools
    "Aa", "文字", "文本" -> "LetterT"
    "字体" -> "Type"
    "字形" -> "Bold"
    "排版", "对齐", "左对齐", "居中", "右对齐" -> "AlignLeft"
    "透明度" -> "CircleHalf"
    "颜色" -> "Palette"
    "替换" -> "Replace"
    "图片" -> "ImagePlus"
    "图层", "层级" -> "Layers"
    "画布" -> "LayoutGridCircles"
    "调色" -> "Contrast"
    "裁剪" -> "Crop"
    "调整" -> "SlidersHorizontal"
    "装饰", "组件" -> "Shapes"
    "导出" -> "Download"
    "收起", "关闭", "取消" -> "Close"
    "添加", "添加图片" -> "Plus"
    "重置", "恢复默认", "刷新" -> "Refresh"
    "搜索" -> "Search"
    "间距", "空行", "透明度间距" -> "MoveVertical"
    "撤销" -> "Undo"
    "重做" -> "Redo"
    else -> "More"
}

@Composable
internal fun XingtuV4DockIcon(kind: String, tint: Color, modifier: Modifier = Modifier) {
    val lucideKey = when (kind) {
        "LetterT", "文字", "文本", "Aa" -> "text-initial"
        "Type", "字体" -> "type"
        "Bold", "字形" -> "bold"
        "Shapes", "Style", "样式", "装饰", "组件" -> "shapes"
        "AlignLeft", "排版", "对齐", "左对齐", "居中", "右对齐" -> "text-align-start"
        "CircleHalf", "透明度" -> "circle-half"
        "Contrast", "调色" -> "contrast"
        "ImagePlus", "图片" -> "image-plus"
        "Layers", "图层", "层级" -> "layers"
        "Star", "图文收藏", "收藏" -> "star"
        "LayoutGridCircles", "画布", "版式" -> "layout-grid-circles"
        "Replace", "替换" -> "replace"
        "SlidersHorizontal", "调整" -> "sliders-horizontal"
        "Crop", "裁剪" -> "crop"
        "Download", "导出" -> "download"
        "Trash2", "删除", "删除多选", "删除图层", "移除", "移除图片" -> "trash-2"
        "Copy" -> "copy"
        "Clipboard" -> "clipboard"
        "Duplicate" -> "copy-plus"
        "ArrowUp" -> "arrow-up"
        "ArrowDown" -> "arrow-down"
        "ArrowUpToLine" -> "arrow-up-to-line"
        "ArrowDownToLine" -> "arrow-down-to-line"
        "Eye" -> "eye"
        "EyeOff" -> "eye-off"
        "Lock" -> "lock"
        "LockOpen" -> "lock-open"
        "Close" -> "close"
        "Check" -> "check"
        "ArrowUpDown" -> "sort"
        "Paintbrush" -> "paintbrush-vertical"
        "Settings2" -> "settings"
        "Pencil" -> "pencil"
        "ListChecks" -> "list-checks"
        "ListX" -> "list-x"
        "SquareMinus" -> "square-minus"
        "Pencil" -> "pencil"
        "ListChecks" -> "list-checks"
        "ListX" -> "list-x"
        "SquareMinus" -> "square-minus"
        "ListPlus" -> "list-plus"
        "ListMinus" -> "list-minus"
        "CheckSquare" -> "check-square"
        "Palette" -> "palette"
        else -> null
    }
    if (lucideKey != null) {
        Icon(
            imageVector = AppLineIcons.vector(lucideKey),
            contentDescription = kind,
            tint = tint,
            modifier = modifier
        )
    } else {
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
        val iconKind = when (kind) {
            "文字", "文字A", "文本", "标题" -> "LetterT"
            "字体" -> "Type"
            "字形" -> "Bold"
            "样式" -> "Shapes"
            "描边", "边框" -> "Outline"
            "阴影" -> "Shadow"
            "发光" -> "Glow"
            "背景", "背景图片" -> "Background"
            "排版", "对齐", "左对齐", "居中", "右对齐", "文案", "列表" -> "AlignLeft"
            "透明度" -> "CircleHalf"
            "颜色" -> "Color"
            "调色" -> "Contrast"
            "图片", "相册", "动图" -> "Image"
            "图层", "层级" -> "Layers"
            "图文收藏", "收藏" -> "Star"
            "画布" -> "LayoutGridCircles"
            "替换", "切换" -> "Replace"
            "调整", "设置", "调节" -> "SlidersHorizontal"
            "裁剪" -> "Crop"
            "装饰", "组件" -> "Shapes"
            "导出" -> "Download"
            "导入" -> "Upload"
            "删除", "删除多选", "移除", "移除图片" -> "Trash2"
            "上移", "前插空行" -> "ArrowUp"
            "下移", "后插空行" -> "ArrowDown"
            "置顶" -> "ArrowUpToLine"
            "置底" -> "ArrowDownToLine"
            "复制", "创建副本", "备份" -> "Copy"
            "粘贴" -> "Clipboard"
            "格式刷" -> "FormatPaint"
            "应用格式", "确认", "完成", "成功" -> "Check"
            "全选" -> "CheckSquare"
            "显示", "预览" -> "Eye"
            "隐藏" -> "EyeOff"
            "锁定" -> "Lock"
            "解锁" -> "LockOpen"
            "圆角" -> "Corner"
            "顺序" -> "ArrowUp"
            "关闭" -> "Close"
            "返回", "后退" -> "Back"
            "添加", "添加图片", "新增" -> "Plus"
            "重置", "恢复默认", "刷新" -> "Refresh"
            "原始", "95％", "全宽", "尺寸", "大小", "缩放", "悬浮窗", "边距", "卡片版" -> "Square"
            "间距", "空行" -> "MoveVertical"
            "搜索" -> "Search"
            "撤销" -> "Undo"
            "重做" -> "Redo"
            "编辑" -> "Edit"
            "随机" -> "Shuffle"
            "移动", "拖动" -> "Move"
            "更多" -> "More"
            "我的", "公众号账号" -> "User"
            "版式", "朋友圈版" -> "LayoutGridCircles"
            "emoji" -> "Circle"
            "往期", "历史" -> "Clock"
            "抖音版" -> "Music"
            "JSON" -> "Code"
            "本地保存" -> "Save"
            "警告" -> "Alert"
            "提示" -> "Info"
            else -> kind
        }
        when (iconKind) {
            "LetterT" -> { line(.22f,.25f,.78f,.25f); line(.50f,.25f,.50f,.80f) }
            "Type" -> { line(.16f,.24f,.48f,.24f); line(.32f,.24f,.32f,.78f); line(.60f,.38f,.84f,.38f); line(.72f,.38f,.72f,.76f) }
            "Bold" -> { line(.30f,.18f,.30f,.82f); line(.30f,.18f,.66f,.18f); line(.66f,.18f,.66f,.50f); line(.30f,.50f,.66f,.50f); line(.66f,.50f,.66f,.82f); line(.30f,.82f,.66f,.82f) }
            "Style" -> { rect(.18f,.18f,.64f,.64f,.04f); line(.30f,.40f,.70f,.40f); line(.30f,.60f,.60f,.60f) }
            "Outline" -> { rect(.18f,.18f,.64f,.64f,.04f); line(.34f,.48f,.66f,.48f); line(.50f,.34f,.50f,.70f) }
            "Shadow" -> { rect(.14f,.14f,.52f,.52f,.02f); rect(.34f,.34f,.52f,.52f,.02f) }
            "Glow" -> { drawCircle(tint,w*.27f,Offset(w*.5f,h*.5f),style=stroke); drawCircle(tint,w*.06f,Offset(w*.5f,h*.5f)) }
            "Background" -> { rect(.16f,.16f,.68f,.68f,.03f); line(.16f,.62f,.84f,.62f) }
            "AlignLeft" -> { line(.20f,.24f,.80f,.24f); line(.20f,.43f,.62f,.43f); line(.20f,.62f,.76f,.62f); line(.20f,.81f,.52f,.81f) }
            "CircleHalf" -> { drawCircle(tint,w*.34f,Offset(w*.5f,h*.5f),style=stroke); line(.50f,.16f,.50f,.84f) }
            "Color" -> { drawCircle(tint,w*.30f,Offset(w*.5f,h*.5f),style=stroke); drawCircle(tint,w*.055f,Offset(w*.5f,h*.5f)) }
            "ImagePlus" -> { rect(.10f,.18f,.62f,.64f,.03f); path(.18f,.68f,.34f,.50f,.46f,.62f); line(.76f,.48f,.76f,.82f); line(.59f,.65f,.93f,.65f) }
            "Image" -> { rect(.12f,.18f,.76f,.64f,.03f); path(.20f,.68f,.38f,.48f,.52f,.62f,.66f,.46f,.80f,.68f); drawCircle(tint,w*.045f,Offset(w*.68f,h*.34f),style=stroke) }
            "Layers" -> { path(.50f,.18f,.84f,.36f,.50f,.54f,.16f,.36f,.50f,.18f); path(.18f,.52f,.50f,.69f,.82f,.52f); path(.18f,.68f,.50f,.85f,.82f,.68f) }
            "Star" -> path(.50f,.14f,.61f,.40f,.88f,.42f,.67f,.60f,.74f,.86f,.50f,.72f,.26f,.86f,.33f,.60f,.12f,.42f,.39f,.40f,.50f,.14f)
            "LayoutGridCircles" -> { drawCircle(tint,w*.105f,Offset(w*.32f,h*.32f),style=stroke); drawCircle(tint,w*.105f,Offset(w*.68f,h*.32f),style=stroke); drawCircle(tint,w*.105f,Offset(w*.32f,h*.68f),style=stroke); drawCircle(tint,w*.105f,Offset(w*.68f,h*.68f),style=stroke) }
            "Replace" -> { line(.18f,.34f,.80f,.34f); path(.66f,.20f,.82f,.34f,.66f,.48f); line(.82f,.66f,.20f,.66f); path(.34f,.52f,.18f,.66f,.34f,.80f) }
            "SlidersHorizontal" -> { line(.16f,.26f,.84f,.26f); line(.16f,.50f,.84f,.50f); line(.16f,.74f,.84f,.74f); rect(.32f,.17f,.12f,.18f,.05f); rect(.62f,.41f,.12f,.18f,.05f); rect(.42f,.65f,.12f,.18f,.05f) }
            "Contrast" -> { drawArc(tint, -90f, 180f, true, Offset(w*.16f,h*.16f), Size(w*.68f,h*.68f)); drawCircle(tint,w*.34f,Offset(w*.5f,h*.5f),style=stroke) }
            "Shapes" -> { rect(.14f,.20f,.34f,.34f,.02f); drawCircle(tint,w*.16f,Offset(w*.68f,h*.36f),style=stroke); path(.48f,.82f,.68f,.52f,.88f,.82f,.48f,.82f) }
            "Crop" -> { path(.24f,.42f,.24f,.24f,.42f,.24f); path(.58f,.24f,.76f,.24f,.76f,.42f); path(.24f,.58f,.24f,.76f,.42f,.76f); path(.58f,.76f,.76f,.76f,.76f,.58f) }
            "Download" -> { line(.50f,.14f,.50f,.68f); path(.28f,.48f,.50f,.70f,.72f,.48f); line(.18f,.82f,.82f,.82f) }
            "Trash2" -> { line(.18f,.28f,.82f,.28f); line(.34f,.20f,.34f,.12f); line(.34f,.12f,.66f,.12f); line(.66f,.12f,.66f,.20f); path(.26f,.32f,.30f,.84f,.70f,.84f,.74f,.32f); line(.43f,.42f,.43f,.72f); line(.57f,.42f,.57f,.72f) }
            "ArrowUp" -> { line(.50f,.82f,.50f,.20f); path(.28f,.42f,.50f,.18f,.72f,.42f) }
            "ArrowDown" -> { line(.50f,.18f,.50f,.80f); path(.28f,.58f,.50f,.82f,.72f,.58f) }
            "ArrowUpToLine" -> { line(.50f,.76f,.50f,.30f); path(.30f,.48f,.50f,.28f,.70f,.48f); line(.18f,.16f,.82f,.16f) }
            "ArrowDownToLine" -> { line(.50f,.22f,.50f,.68f); path(.30f,.50f,.50f,.70f,.70f,.50f); line(.18f,.84f,.82f,.84f) }
            "Copy" -> { rect(.28f,.28f,.54f,.54f,.02f); path(.18f,.62f,.18f,.14f,.64f,.14f) }
            "Duplicate" -> { rect(.18f,.18f,.52f,.52f,.02f); rect(.34f,.34f,.52f,.52f,.02f); line(.72f,.12f,.72f,.30f); line(.63f,.21f,.81f,.21f) }
            "Clipboard" -> { rect(.22f,.18f,.56f,.68f,.03f); rect(.38f,.12f,.24f,.14f,.03f); line(.34f,.46f,.66f,.46f); line(.34f,.62f,.60f,.62f) }
            "FormatPaint" -> { rect(.20f,.18f,.60f,.48f,.02f); line(.32f,.38f,.68f,.38f); line(.32f,.52f,.58f,.52f); line(.50f,.66f,.50f,.86f) }
            "CheckSquare" -> { rect(.16f,.16f,.68f,.68f,.03f); path(.30f,.50f,.44f,.64f,.72f,.34f) }
            "Check", "确认", "成功" -> path(.18f,.52f,.40f,.74f,.82f,.26f)
            "Eye" -> { path(.12f,.50f,.30f,.32f,.50f,.26f,.70f,.32f,.88f,.50f,.70f,.68f,.50f,.74f,.30f,.68f,.12f,.50f); drawCircle(tint,w*.09f,Offset(w*.5f,h*.5f),style=stroke) }
            "EyeOff" -> { path(.14f,.50f,.30f,.34f,.50f,.28f,.70f,.34f,.86f,.50f); line(.18f,.18f,.82f,.82f) }
            "Lock" -> { rect(.22f,.42f,.56f,.42f,.03f); path(.34f,.42f,.34f,.30f,.42f,.18f,.58f,.18f,.66f,.30f,.66f,.42f) }
            "LockOpen" -> { rect(.22f,.42f,.56f,.42f,.03f); path(.34f,.42f,.34f,.30f,.42f,.18f,.58f,.18f) }
            "MoveVertical" -> { line(.50f,.18f,.50f,.82f); path(.32f,.36f,.50f,.18f,.68f,.36f); path(.32f,.64f,.50f,.82f,.68f,.64f) }
            "Corner" -> { path(.20f,.80f,.20f,.36f,.36f,.20f,.80f,.20f) }
            "Plus", "添加", "新增" -> { line(.50f,.16f,.50f,.84f); line(.16f,.50f,.84f,.50f) }
            "Close" -> { line(.24f,.24f,.76f,.76f); line(.76f,.24f,.24f,.76f) }
            "Refresh" -> { path(.78f,.34f,.76f,.18f,.58f,.12f,.34f,.16f,.18f,.34f,.16f,.58f,.28f,.76f,.50f,.82f,.72f,.72f); path(.78f,.14f,.78f,.36f,.56f,.36f) }
            "Back" -> path(.66f,.18f,.34f,.50f,.66f,.82f)
            "Undo" -> { path(.38f,.28f,.18f,.28f,.18f,.48f); path(.18f,.28f,.48f,.28f,.72f,.38f,.82f,.58f) }
            "Redo" -> { path(.62f,.28f,.82f,.28f,.82f,.48f); path(.82f,.28f,.52f,.28f,.28f,.38f,.18f,.58f) }
            "Edit" -> { line(.24f,.76f,.66f,.34f); line(.58f,.26f,.74f,.42f); line(.18f,.84f,.42f,.80f) }
            "Shuffle" -> { line(.20f,.30f,.80f,.70f); line(.20f,.70f,.80f,.30f); path(.66f,.18f,.82f,.30f,.66f,.42f) }
            "Move" -> { line(.50f,.18f,.50f,.82f); line(.18f,.50f,.82f,.50f); path(.38f,.30f,.50f,.18f,.62f,.30f); path(.38f,.70f,.50f,.82f,.62f,.70f) }
            "More" -> { drawCircle(tint,w*.05f,Offset(w*.22f,h*.5f)); drawCircle(tint,w*.05f,Offset(w*.50f,h*.5f)); drawCircle(tint,w*.05f,Offset(w*.78f,h*.5f)) }
            "User" -> { drawCircle(tint,w*.14f,Offset(w*.5f,h*.30f),style=stroke); path(.20f,.84f,.20f,.72f,.32f,.60f,.68f,.60f,.80f,.72f,.80f,.84f) }
            "Clock" -> { drawCircle(tint,w*.34f,Offset(w*.5f,h*.5f),style=stroke); line(.50f,.28f,.50f,.50f); line(.50f,.50f,.68f,.60f) }
            "Music" -> { line(.62f,.16f,.62f,.66f); line(.62f,.16f,.82f,.22f); drawCircle(tint,w*.12f,Offset(w*.42f,h*.72f),style=stroke) }
            "Code" -> { path(.40f,.28f,.22f,.50f,.40f,.72f); path(.60f,.28f,.78f,.50f,.60f,.72f) }
            "Save" -> { rect(.18f,.14f,.64f,.72f,.03f); line(.32f,.14f,.32f,.40f); line(.68f,.14f,.68f,.40f); rect(.32f,.56f,.36f,.22f,.02f) }
            "Alert" -> { path(.50f,.14f,.86f,.82f,.14f,.82f,.50f,.14f); line(.50f,.38f,.50f,.60f); drawCircle(tint,w*.035f,Offset(w*.5f,h*.72f)) }
            "Info" -> { drawCircle(tint,w*.34f,Offset(w*.5f,h*.5f),style=stroke); line(.50f,.44f,.50f,.68f); drawCircle(tint,w*.035f,Offset(w*.5f,h*.30f)) }
            "Upload" -> { line(.50f,.72f,.50f,.18f); path(.28f,.40f,.50f,.18f,.72f,.40f); line(.18f,.82f,.82f,.82f) }
            "Circle" -> drawCircle(tint,w*.32f,Offset(w*.5f,h*.5f),style=stroke)
            "Square" -> rect(.16f,.16f,.68f,.68f,.03f)
            "Search" -> { drawCircle(tint,w*.25f,Offset(w*.42f,h*.42f),style=stroke); line(.60f,.60f,.86f,.86f) }
            else -> { rect(.16f,.16f,.68f,.68f,.03f); line(.30f,.50f,.70f,.50f) }
        }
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
