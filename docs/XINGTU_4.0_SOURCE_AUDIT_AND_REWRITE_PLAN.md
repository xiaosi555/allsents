# 醒图 4.0 原版逻辑审计与重写决策

> 日期：2026-11-29  
> 仓库：xiaosi555/allsents  
> 目标分支：`feature/xingtu-4.0-framework`  
> 审计基线：`native-overlay/app/src/main/java/com/shiwanju/app/ui/ArticleEditorScreen.kt`（原版醒图页面）  
> 注意：本报告是源码静态审计，不代表 Android 运行验收。4.0 不以醒图 3.0 为代码基线。

## 1. 审计结论

原版醒图不是一个单纯的 Compose 页面，而是 **Jetpack Compose + Android WebView + JavaScript 编辑运行时** 的混合编辑器：

- Compose 管理页面、导航、面板、弹窗、原生文件选择器和本地资源。
- AndroidView 承载 WebView。
- WebView 内部以 HTML/CSS/JavaScript 画布呈现和编辑内容。
- JavaScript 通过 `ArticleEditorBridge` 回传内容变化、模块选中、图片选中、文字选中和预览变化。
- Compose 再通过 `evaluateJavascript` 向 WebView 下发命令。

因此，不能把整个原版页面复制成 4.0，也不能只复制导航 UI。应先拆分“页面框架、画布运行时、对象选择协议、编辑业务”四层，再独立实现 4.0 的前两层和最小对象显示能力。

## 2. 已确认的页面组成与职责

### 2.1 原生 Compose 层

`ArticleEditorScreen(vm, onBack)` 是原版醒图主 Composable。源码中包含大量页面状态，例如：

- 当前一级面板 `activePanel`、文字二级标签 `text2MainTab`。
- 二级面板开关 `showToolPopup`、画布浮层 `showCanvasPopup`、面板高度 `toolPanelHeightDp`。
- 预览状态 `previewMode`、文章列表/版本/文章信息状态。
- 文字、图片、模块选中状态。
- 裁切、模板、素材、导入导出等业务状态。

面板高度状态被限制在 100–400dp，初始值为 100dp。当前页面状态横跨导航、画布、选择、数据和大量业务弹窗，存在明显的职责聚合问题。

### 2.2 画布层

画布由 `AndroidView` 创建并持有 WebView。WebView 不是纯展示容器，它还负责：

- contenteditable 编辑区域。
- HTML 内容载入和变更。
- JavaScript 文字选区、图片选择、模块选择和拖动。
- 选区保存/恢复、插入 HTML、撤销/重做。
- 对象操作和画布内部状态。

原生 Compose 和 WebView 两侧都持有与编辑相关的状态，跨边界同步正确性是整个编辑器的关键。

### 2.3 Bridge 通信层

基础源码中的 `ArticleEditorBridge` 通过 `@JavascriptInterface` 接收五类回调：

| 回调 | 作用 |
|---|---|
| `changed` | 内容变化 |
| `blockSelected` | 模块选择 |
| `imageSelected` | 图片选择 |
| `textSelected` | 文字选择 |
| `previewChanged` | 预览变化 |

回调通过主线程 Handler 转发到 Compose。Compose 侧的 `runJs` 使用 `evaluateJavascript` 下发命令，并更新保存状态和待保存计数。

构建补丁 Stage B 又扩展了结构化 `EditorSelectionState`，包含对象类型、对象 ID、折叠状态、坐标、尺寸和多选 ID。说明原有简单布尔/字符串选择回调不足以支撑复杂选择状态，后来通过额外补丁逐步扩展。

### 2.4 入口与路由层

构建脚本 `ensure_article_editor_route.py` 会在生成的 Android 工程中：
- 给 `MainActivity` 增加 `xingtu_article_editor` 独立路由。
- 将排版页 TopBar 的相机图标放在“编辑”按钮左侧。
- 保留秀米入口在“编辑”右侧。
- 返回时把页面状态切回 `layout`。

仓库并未直接提交完整的 `source/ShiWanJu-Android` Android 工程；构建流程会将 overlay 和补丁脚本作用到生成/解包后的工程。因此，后续必须核对构建工作流实际注入的最终源码，不能只看 overlay 文件就宣称最终 APK 已接入。

## 3. 现有实现的风险与重写判断

以下分为“已由源码确认”和“需要运行验证”，不把静态推断写成已发生故障。

| 项目 | 静态审计发现 | 4.0 决策 |
|---|---|---|
| 页面状态 | 一个 Composable 聚合导航、画布、文章、模板、素材、裁切和弹窗等大量状态 | 重写为分层状态模型，导航/面板/画布选择/业务状态隔离 |
| 导航与面板 | `activePanel`、`showToolPopup`、`showCanvasPopup`、高度等多个状态共同控制显示 | 重写为单一明确的导航状态与面板状态，避免互相矛盾 |
| Compose/WebView 同步 | 两端分别保存内容与选择状态，使用异步 JS 回调和 evaluateJavascript | 设计明确的消息协议、对象 ID、事件顺序和生命周期处理 |
| 选择协议 | 原始 Bridge 同时使用 String/Boolean 回调；后续 Stage B 又增加结构化选择状态 | 4.0 从一开始采用结构化对象选择协议，不保留重复的旧回调路径 |
| 画布运行时 | WebView 同时承担 DOM 渲染、编辑、选区、拖动和历史记录 | 第一阶段只实现最小可展示画布；编辑命令和历史业务不接入 |
| 业务耦合 | 页面状态和工具实现与文章保存、素材、模板等业务交织 | 4.0 第一阶段彻底剥离业务逻辑，只保留框架所需状态 |
| 构建注入 | 原版功能依赖多份 Python 补丁脚本修改生成工程 | 4.0 尽量使用独立 Kotlin 文件和明确路由，减少脆弱的文本锚点补丁 |
| 验收方式 | 静态脚本检查无法证明真机点击、同步和渲染正常 | 建立导航/面板/对象显示专项检查，再做 APK 和真机验收 |

## 4. 第一阶段 4.0 应采用的独立结构

建议采用以下职责边界（文件名可在检查工程包结构后最终确定）：

1. `XingtuEditorScreenV4.kt`：页面根布局、返回行为和组件装配。
2. `XingtuV4Navigation.kt`：一级导航模型、选中态和切换。
3. `XingtuV4PanelHost.kt`：二级非模态底部面板容器，只处理显示、展开、收起和层级。
4. `XingtuV4Canvas.kt`：画布区域、基础滚动和对象呈现。
5. `XingtuV4ObjectModel.kt`：文字/图片对象的最小数据模型和稳定 ID。
6. `XingtuV4Selection.kt`：统一选择状态；只负责对象类型、对象 ID 和选择变化。
7. `XingtuV4ToolCatalog.kt`：文字/图片功能名称清单，只渲染名称，不绑定命令。

若第一阶段画布使用 WebView，必须将其限制为显示和选择桥接；不得复用原版庞大的 JS 编辑器脚本。若 Compose 原生对象层可以满足当前展示需求，则优先使用 Compose，避免为了复刻旧技术而引入不必要的 WebView 复杂度。最终选择以原版画布实际 HTML 结构和所需对象保真度为依据。

## 5. 第一阶段交互状态约定

- 页面初始：显示画布与一级导航；二级面板默认关闭。
- 点击一级导航：只更新当前一级导航，并按明确规则显示/关闭二级面板。
- 二级面板：作为一级导航上方的独立非模态面板，不在面板内部重复一级导航。
- 面板最大高度按现有产品约束执行（不擅自扩展）；拖动面板展开/收起必须有唯一状态来源。
- 画布文字对象被选中：显示文字功能名称导航栏。
- 画布图片对象被选中：显示图片功能名称导航栏。
- 文字/图片名称点击：第一阶段仅保留点击反馈或选中态，不执行编辑、不弹出工具面板、不改变对象属性。
- 选择对象变化或清空选择：对应对象导航栏切换或隐藏，不允许残留上一个对象的面板状态。
- 页面返回：返回排版页，不修改原版醒图或秀米页面状态。

## 6. 不从原版复制的代码范围

第一阶段不复制原版的：
- 文章创建/保存/自动保存/版本历史。
- HTML/Markdown/文章包导入导出。
- 模板、样式收藏、模板包管理。
- 图片素材库、文件选择、图片替换和像素裁切。
- 文字字体/颜色/阴影/描边等工具面板。
- 组件、表格、图层、多选拖动和模块属性编辑。
- 撤销/重做、格式刷、查找替换和兼容性检查。
- 原版全部编辑 JavaScript、业务 Bridge 和大规模页面状态。

只参考这些功能中能够解释画布对象如何呈现与选择的必要协议，不复用其编辑业务。

## 7. 后续实现前仍需核查

- [x] 从 APK 构建工作流确认 Android 工程来源为 `ShiWanJu-Android-deploy.zip`，并确认 overlay 注入顺序。
- [ ] 获取原版画布 HTML/CSS/JS 初始化片段，确认空白画布与文字/图片对象的最小呈现方式。
- [ ] 核对原版 Compose 布局的实际一级导航位置、底部面板覆盖关系和返回处理。
- [ ] 核对原版选择回调在 Stage B/C 补丁应用后的最终形式，确认结构化选择状态是否唯一生效。
- [ ] 明确 4.0 是否使用 WebView 作为显示层；只在对象保真确有必要时采用。
- [ ] 实现独立页面、独立路由和排版页入口。
- [ ] 编译并验证入口与导航/面板/对象显示链路。

## 8. 本轮审计状态

- [x] 定位原版醒图 Compose 主页面。
- [x] 确认 Compose + WebView + JavaScript 的混合架构。
- [x] 确认原始 Bridge 的回调职责。
- [x] 确认 Stage B 引入结构化选择状态的演进方向。
- [x] 确认排版页入口和 MainActivity 路由由构建期脚本接入。
- [x] 明确 4.0 不以 3.0 为迁移来源。
- [ ] 获取最终合成源码并完成运行时链路核查。
- [ ] 完成 4.0 独立框架实现。
- [ ] 编译和 APK 验收。
