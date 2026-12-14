# Readest Android 独立重构实施记录

更新时间：2026-12-05  
目标仓库：`xiaosi555/allsents`  
目标分支：`allsents_1.0`  
参考项目：`https://github.com/xiaosi555/readest`

## 1. 项目边界

- 新增的 Readest 是 allsents 内独立的 Kotlin + Jetpack Compose 阅读器实现。
- 原有 Reader 页面、源码、数据及入口继续保留，不将旧 Reader 改名或覆盖。
- 仅参考 Readest 可观察的界面层级、交互流程和功能组织；不复制上游实现代码。
- 不引入 Readest 的 AGPL-3.0 源码，不改变 allsents 当前许可证。
- 新 Readest 当前只承诺实际完成并经过验证的功能；尚未接入的 EPUB、PDF、精确标注和声屿 TTS 不显示为已支持。

## 2. 参考结构映射

| Readest 的职责 | Android 独立实现 | 当前状态 |
|---|---|---|
| Library / BooksGrid | ReadestLibraryPage、ReadestLibraryScreen | 第一轮完成 |
| Reader orchestration | ReadestReaderScreen | MVP，仍需拆分状态协调 |
| HeaderBar | ReadestReaderScreen 顶部栏 | 基础完成 |
| MobileFooterBar / NavigationBar | ReadestReaderScreen 五入口底栏 | 基础完成 |
| NavigationPanel | ReadestReaderSettingsPanels.kt：阅读进度面板 | 已拆为独立 Composable，仍使用像素滚动定位 |
| ColorPanel | ReadestReaderSettingsPanels.kt：阅读主题面板 | 已拆为独立 Composable，系统亮度尚未接入 |
| FontLayoutPanel | ReadestReaderSettingsPanels.kt：字号、行距、页边距设置 | 已拆为独立 Composable；字体家族/段落排版待补 |
| SideBar / TabNavigation | ReadestSidePanel | 本轮新增：目录、标注、书签三标签 |
| TOCView | ReadestSidePanel 目录标签 | Markdown 标题树基础版 |
| Annotator | 标注标签 | 目前是结构入口，精确选区/持久化高亮未完成 |
| Bookmarks | 书签标签 | 新增、定位、删除已接入 |
| BookView / document engine | 当前 Compose Markdown 行渲染 | MVP，尚非完整文档引擎 |
| TTS mini/player | 暂未接入声屿 | 未完成 |

## 2.1 上游 Readest 结构核对（2026-12-06）

本轮直接核对上游 `readest/readest` 的当前目录结构，而不是只按名称猜测功能：

- 书库入口：`src/app/library/page.tsx`，由 `LibraryHeader`、`RecentShelf`、`Bookshelf`、`BookItem`、导入菜单、搜索/排序/筛选和选择模式等组件组成。
- 阅读主流程：`src/app/reader/components/Reader.tsx` 负责阅读器外层生命周期、系统 UI、屏幕常亮和全局弹层；`ReaderContent` 承载文档阅读内容。
- 阅读工具栏：`HeaderBar` 与 `MobileFooterBar` 分离；底栏组合 `ColorPanel`、`NavigationPanel`、`FontLayoutPanel` 和 `NavigationBar`。
- 阅读侧栏：`SideBar` 组合目录、搜索、标注/笔记等内容；`TabNavigation` 管理目录、标注、书签等标签。
- 正文引擎：`FoliateViewer` 是核心阅读视图的一部分，不能用简单逐行 Text 渲染冒充完整 EPUB/PDF 引擎。
- 其他重要能力：注释工具、书签、搜索结果导航、自动滚动、TTS 播放器、阅读统计、页面状态和同步。

独立 Android 版本继续使用 Kotlin/Compose 重写这些交互职责，不复制上游实现代码。现阶段优先完成手机端可验证的阅读主流程，再按组件边界逐步补齐书库管理、真实文档引擎、标注和朗读。

## 3. 本轮变更

### Reader 页面组件拆分（本轮继续）

- 新增 `ReadestReaderChrome.kt`，将阅读顶部栏 `ReadestHeaderBar` 与手机底部导航 `ReadestMobileFooterBar` 拆为独立 Composable。
- `ReadestReaderScreen.kt` 改为调用独立组件，书签、搜索、目录等动作仍由阅读页状态协调器管理，避免把业务状态下沉到纯 UI 组件。
- 安装脚本同步复制新组件文件；主页原有 Readest 卡片入口保持 `readest_library` 路由。



### 新增

- `ReadestSidePanel.kt`
  - 独立的全屏阅读导航侧栏。
  - 采用目录、标注、书签三个标签。
  - 目录条目按 Markdown 标题层级缩进，支持目录内关键词过滤与父子章节展开/收起。
  - 当前阅读章节在目录中以主题色标记，并提供当前章节状态。
  - 点击目录或书签可关闭侧栏并回到正文定位。
  - 书签列表支持定位和删除。
  - 标注标签提供独立入口和空状态，不伪装成已完成的高亮管理功能。

### 修改

- `ReadestReaderScreen.kt`
  - 顶栏目录入口和底栏目录入口打开目录侧栏。
  - 顶栏添加书签后打开书签标签。
  - 目录/书签不再与字体、主题、进度等底部设置面板共用同一种弹层。
  - 其余主题、字号、进度面板继续独立存在。
- `install_reader_ui.py`
  - 安装 Readest 时同步复制 `ReadestSidePanel.kt`。
  - 保持旧 Reader 文件复制和入口路由不变。

### 本轮继续推进（2026-12-05）

- 目录树增加父子章节展开/收起：根据 Markdown 标题级别识别子级，点击箭头折叠/展开当前章节；折叠状态仅作用于当前目录面板，不修改原文。
- 搜索时优先展示匹配标题，避免折叠状态隐藏搜索结果；清空搜索后恢复目录树折叠视图。

- 确认主页已有独立「Readest」卡片，点击路由为 `readest_library`，直接进入新书库；没有重复添加入口。
- 确认旧 Reader 仍使用 `reader_library`，新旧入口与路由分离。
- 阅读页顶部栏继续由 `ReadestHeaderBar` 独立承载。
- 底部五入口由 `ReadestMobileFooterBar` 承载，当前激活面板显示主题色，重复点击颜色/进度/字体/朗读入口可收起。
- 新增 `ReadestFooterPanel.kt`，将颜色、进度、字体等设置由模态 BottomSheet 改为固定在底部导航上方的非模态面板容器，面板高度限制为 200–400dp，保留顶部拖柄视觉。
- 安装脚本同步复制新增的 `ReadestFooterPanel.kt`。

本轮仍未声称完成真实文本范围标注、EPUB/PDF 引擎或声屿 TTS。

### 阅读页沉浸式工具栏（2026-12-06）

- 阅读正文单击可切换顶部工具栏与底部导航的显示/隐藏，便于沉浸阅读。
- 系统返回键在搜索/面板之后优先恢复隐藏的工具栏，不直接退出阅读页。
- 目录、书签、设置面板打开时不因正文点击误触发工具栏切换。
- 当前实现已提交，等待 Kotlin 编译与 APK 构建验证；长按文本选择应保持可用，仍需真机验收。

## 4. 下一阶段实施顺序

### 阶段 A：页面组件拆分
1. 将 HeaderBar、正文容器、MobileFooterBar 拆成独立 Composable。
2. 将 Color、Progress、Font 面板拆分为独立组件。
3. 将页面状态与持久化仓库分离。
4. 保持 Readest 与旧 Reader 的源码、路由和数据键隔离。

### 阶段 B：导航和文档位置模型
1. 目录搜索与当前章节提示已完成基础版；后续补父子节点展开/收起。
2. 阅读位置由滚动像素升级为稳定的段落/文本锚点。
3. 字体变化、屏幕旋转和重新打开文档后恢复语义位置。
4. 搜索结果与目录定位共用文档位置模型。

### 阶段 C：标注系统
1. 接入真实文本选区范围，不用整段模拟选区。
2. 建立高亮、颜色、笔记和删除的数据模型。
3. 侧栏标注标签列出真实标注并支持定位。
4. 文档变化后使用文本上下文锚点恢复范围，无法唯一匹配时不猜测。

### 阶段 D：文档引擎
1. 定义 ReaderDocumentEngine 接口及能力声明。
2. 完整 Markdown/CommonMark/GFM 渲染和链接、图片、代码块处理。
3. TXT 编码检测与章节识别。
4. 独立评估 EPUB 与 PDF 引擎、许可证、体积和 Android 兼容性。

### 阶段 E：朗读
1. 先确认声屿公开服务协议。
2. 只有存在明确 exported Binder/AIDL/SDK 协议时才接入声屿内部引擎。
3. 实现朗读控制器、迷你播放器、完整播放器、段落同步和生命周期释放。
4. 不以 Android 系统 TTS 占位冒充声屿离线 TTS。

### 阶段 F：书库与回归
1. 书籍元数据、封面、重复导入、错误恢复。
2. 长文性能、低内存、横竖屏和平板布局。
3. 旧 Reader 和 allsents 其他页面回归。

### 阅读设置面板独立化（2026-12-05）

- 新增 `ReadestReaderSettingsPanels.kt`，将字体与排版、阅读主题、阅读进度、更多文档信息拆成独立 Composable。
- 阅读页只保留面板选择和状态协调，设置 UI 不再全部堆叠在 `ReadestReaderScreen.kt`。
- 底部第五项调整为「更多」，不再用朗读图标暗示声屿 TTS 已经接入；更多面板明确区分当前可用能力与后续接入项。
- 修正书库数量字符串和最近阅读项目 key 的插值问题，避免书籍数量显示为模板文本以及最近阅读条目使用重复 key。
- 安装脚本增加复制 `ReadestReaderSettingsPanels.kt`。

## 5. 本轮验收状态

- [x] 新旧 Reader 独立入口和源码边界保持。
- [x] 新增独立 Readest 导航侧栏组件。
- [x] 目录、标注、书签三个标签显示。
- [x] 目录与书签点击定位、书签删除接入。
- [x] 目录关键词过滤与当前阅读章节状态提示。
- [x] 目录父子章节展开/收起基础交互。
- [x] 安装脚本列入新增组件（含 `ReadestReaderChrome.kt`）。
- [ ] 本轮设置面板拆分及书库修正后的 Kotlin 编译检查（等待 Actions）。
- [ ] 本轮设置面板拆分及书库修正后的 APK 构建（等待 Actions）。
- [ ] 真机侧栏交互、返回键、系统安全区验收。
- [ ] 标注真实选区及数据持久化。

## 6. 构建规则

每个阶段独立提交。先检查安装脚本，再运行 Kotlin 编译检查；通过后检查 APK 构建与 artifact。构建成功只证明打包通过，不代表真机功能验收完成。失败时先修复，不叠加下一阶段功能。


### 书库检索与排序布局强化（2026-12-06）

- 提交：`ce2c72789b88c6868c8a4a7bc3d0ac1360ea9f93`
- `ReadestLibraryScreen.kt`：搜索框改为更紧凑的胶囊式填充输入区，扩大搜索提示范围；筛选项改为可横向滚动的 chip 行，避免窄屏挤压。
- 排序由二态切换扩展为「最近阅读」「最近添加」「书名 A–Z」三种明确选项，并在菜单中显示当前选中态。
- 书籍网格/列表前增加「全部书籍/当前筛选」标题与结果数量，强化最近阅读区与完整书库的层级。
- 书库排序、筛选仍只使用本地已有元数据；作者检索和更多格式筛选尚未有对应字段/引擎，不宣称已经实现。
- 本次代码提交后需重新运行 Kotlin Compile 与 Debug APK；未通过前不得标记构建成功。


### 书库排序编译错误修复（2026-12-06）

- 修复提交：`2a68c96b5fcb740b1d7db1821ce0b3a5884675d7`
- 原因：书库排序 UI 已切换到 `sortMode`，但筛选排序、菜单摘要和排序对话框仍残留旧变量 `sortNewest`，导致 Kotlin 6 处 Unresolved reference。
- 修复：统一使用 `sortMode`，落实「最近阅读」「最近添加」「书名 A–Z」三种排序；最近阅读按最后打开时间排序，未读书籍回退到添加时间。
- 该提交已触发后续构建；在新一轮 Kotlin Compile 与 APK Build 完成前，状态保持待验证。


### 阅读页底部进度带与主题联动（2026-12-06）

- 阅读页新增常驻但轻量的进度信息带：显示当前阅读百分比、按剩余字符估算的剩余阅读分钟数和细进度条；点击进度带打开原有进度面板。
- 进度带只在工具栏显示且没有打开其他面板时出现，避免与底部面板和目录侧栏重叠。
- 阅读内容顶部安全区由 44dp 调整为与实际 HeaderBar 一致的 52dp，修复工具栏与正文顶部留白不一致；进度带显示时增加正文底部预留空间，避免遮挡末尾文字。
- HeaderBar 与 MobileFooterBar 现在接收当前阅读主题的背景色/文字色，浅色、护眼、羊皮纸、深灰、夜间主题不再出现工具栏仍使用应用默认 surface 色的割裂。
- 底部五入口选中项增加轻量圆角底色，图标与文字统一跟随当前阅读主题。
- 进度时间为基于文本字符数的估算，不是上游引擎的精确剩余时间；当前仍是 Markdown/TXT 基础阅读容器，不宣称已具备 EPUB/PDF 的分页进度引擎。
- 本轮代码提交：`1c421e914175ede4f95ec201f944ce2530425a7d`、`8a0e35a60f600a8e00f94323a3ec6fe50dce757b`、`d4fd18032757ef6421a647419360b96b2b67e435`、`43fe026bbd5dbc809d74bafd5d8d8aecc71787a9`；等待 CI 验证。


### 2026-12-06 阅读面板主题一致性与侧栏优化

- `ReadestFooterPanel.kt`：底部设置面板显式接收当前阅读背景色/文字色，容器不再固定使用应用默认 surface；通过 LocalContentColor 让面板内基础文本继承阅读主题。
- `ReadestSidePanel.kt`：目录/标注/书签侧栏显式接收阅读主题色；侧栏背景、正文文字、分隔线、底部标签选中底色和描边统一跟随当前阅读主题。
- `ReadestReaderScreen.kt`：将阅读主题颜色传入底部设置面板与侧栏，避免阅读页切换为护眼/羊皮纸/夜间后，弹层仍保持应用默认主题造成视觉断层。
- 目录层级、折叠、当前章节高亮、搜索与书签定位逻辑保持原样；本轮只调整视觉容器和颜色继承，不伪称标注列表已接通。
- 本轮提交后需重新检查 Kotlin 编译与 Debug APK；真机截图和系统栏联动仍待验收。


### 2026-12-06 阅读面板主题色完整联动修正

- `ReadestFooterPanel.kt`：除容器背景和文字外，将 Material 3 的主色、背景色、表面色、次级表面色、描边色和次级容器色同步到当前阅读主题，避免滑杆、按钮、主题选中边框和预览卡片继续使用应用全局配色。
- `ReadestSidePanel.kt`：侧栏采用相同的局部 Material 3 色彩方案，目录当前章节、高亮条、书签图标、搜索框和底部标签选中态随阅读主题变化；清理重复 alpha 叠加。
- 对照 Readest 上游 `MobileFooterBar`、`ColorPanel`、`FontLayoutPanel`、`NavigationPanel` 与 `SideBar` 的分层关系，本次修正的是 Android Compose 容器内部主题继承，不宣称完成上游全部交互。
- 本次代码提交后的 Kotlin 编译与 APK 构建待 GitHub Actions 验证；浅色、护眼、羊皮纸、深灰、夜间真机截图仍待验收。


### 2026-12-06 阅读页工具栏与面板动效强化

- `ReadestReaderScreen.kt`：顶部 HeaderBar、底部五入口、阅读进度带、设置面板与目录侧栏增加进入/退出过渡；顶部与底部正文预留区域改为动画插值，工具栏收起/展开时正文区域同步平滑变化。
- `ReadestFooterPanel.kt`：底部设置面板增加明确的关闭按钮，保留顶部拖拽视觉提示；关闭按钮将面板状态复位到 NONE。
- `ReadestReaderChrome.kt`：底部五入口选中态改为图标圆形强调底色，菜单增加字体与排版、阅读主题快捷入口。
- HeaderBar 菜单快捷入口已连接现有字体和主题面板；不改变旧 Reader、主页入口及其他主页区域。
- 对照 Readest 上游 `HeaderBar`、`NavigationBar`、`MobileFooterBar` 的分层关系完成 Android Compose 侧的移动端工具栏/面板过渡。尚未实现上游完整桌面悬停、侧栏拖动尺寸、真实分页引擎和注释工具链。
- 本轮提交：`eaf5a27`、`82cfa84`、`fc9b7a8`、`19c5029`；Kotlin 编译和 APK 构建待 Actions 验证。


### 2026-12-06 阅读工具栏与导航面板第二轮完善

- ReadestReaderChrome.kt：顶部更多菜单将「标注」与「书签列表」拆为独立动作，书签入口直接切换到侧栏书签标签。
- ReadestSidePanel.kt：侧栏宽度改为手机屏幕宽度的 88%，最大 420dp；目录增加「全部折叠/全部展开」操作，按父子标题关系批量切换。
- ReadestFooterPanel.kt：顶部拖动手柄支持向下拖动关闭，超过阈值后执行关闭回调；关闭按钮继续保留。
- ReadestReaderSettingsPanels.kt：阅读进度面板新增 0%、25%、50%、75%、100% 快速定位点，与连续滑杆共用同一滚动定位回调。
- ReadestReaderScreen.kt：新增书签列表菜单动作并连接侧栏状态；旧 Reader、主页布局和其他业务页面未修改。
- 本轮参考上游 HeaderBar、MobileFooterBar、NavigationPanel 的职责拆分，仍为独立 Compose 实现；真实 EPUB/PDF 分页、字符锚点、标注持久化尚未完成。
- 本轮提交后等待 Kotlin Compile 与 APK Build；真机拖动手势和窄屏侧栏仍需设备验收。


### 2026-12-06 书库筛选与阅读排版快捷控制完善

- `ReadestLibraryScreen.kt`：书库格式筛选新增 EPUB、PDF；筛选条改为横向滚动，窄屏不再挤压或压缩分类；搜索支持书名和文件格式关键字，提示语同步调整。
- `ReadestReaderSettingsPanels.kt`：字体与排版面板新增 16/18/20/22sp 字号快捷档、1.4/1.7/2.0 行距快捷档、16/24/32dp 页边距快捷档；每个快捷档均调用现有状态回调，和滑杆双向同步，不是静态装饰。
- 继续保留原有连续滑杆、默认排版与舒适阅读预设；未增加未接入的字体家族或屏幕亮度假控件。
- 本轮 Kotlin Compile 与 Debug APK 必须以本次提交 SHA 对应的 Actions 结果为准。


### 2026-12-06 排版快捷档编译修复

- 上一轮提交 `7094a5a` 的 Kotlin Compile 与 Debug APK 均失败，错误位于 `ReadestReaderSettingsPanels.kt` 的字号快捷档：当前项目 Material3 `FilterChip` 重载不支持传入的 `contentPadding`，导致 label lambda 也被错误解析。
- 本次将字号快捷档改为 Compose `Surface + clickable`，明确绘制选中背景、描边和居中文字，保留 16/18/20/22sp 与字号状态回调的联动。
- 本次修复后重新运行 Kotlin Compile 和 Debug APK；在对应 SHA 的 Actions 全部成功前，不标记构建通过。


### 2026-12-06 阅读正文排版细节优化

- Markdown 正文段落改为两端对齐，并略微增加段后间距，减少长篇阅读时的参差边缘。
- 引用块改为整行布局，强调条与文字顶部对齐，避免短引用时强调条高度固定造成视觉失衡。
- 代码块改为等宽字体并增加行高，代码与普通正文区分更明确。
- 以上均为正文真实渲染样式，不新增无行为的装饰控件；不改变旧 Reader、主页入口和阅读进度存储。


### 2026-12-06 阅读页顶部工具栏收敛

- 顶部工具栏调整为“返回 + 居中书名 + 更多”，避免多个常驻图标挤压窄屏标题。
- 目录、正文搜索、当前位置书签、标注、书签列表、字体排版、阅读主题、文档信息统一收纳到更多菜单，沿用原有操作回调。
- 底部五项移动工具栏保持不变；旧 Reader 与主页入口未修改。


### 2026-12-06 阅读正文与侧栏信息层级优化

- `ReadestReaderScreen.kt`：正文阅读列最大宽度收敛至 720dp，增加上下留白；段落采用两端对齐与更稳定的段后间距，引用块强调条与正文顶部对齐。
- 代码块切换为等宽字体并提高行距，超长代码行可横向滚动，不再挤压整页阅读宽度。
- `ReadestSidePanel.kt`：书签列表显示书签数量、相对阅读进度；当前阅读位置附近的书签增加当前位置标记，避免暴露内部滚动像素值。
- 标注空状态文案改为明确说明标注创建后的归档位置，不再暗示当前已具备未接通的标注编辑能力。
- 目录跳转、书签删除与原有阅读进度/主题/字体存储链路保持原样；未改动旧 Reader、主页和其他页面。
- 真实 EPUB/PDF 排版引擎、跨段落选区和持久化标注仍未完成，本轮只优化已存在的 Markdown 正文与导航侧栏表现。


### 2026-12-06 阅读侧栏编译修复与工具栏视觉增量

- 排查最新历史构建：分支提交 `28e43fa64c2fb818161ad823fa0b489220fc1ffb` 对应 Kotlin Compile #1932 与 APK Build #2061 均失败；两个失败均定位到 `ReadestSidePanel.kt:266:95` 的 Kotlin 语法错误。
- `ReadestSidePanel.kt`：修复书签标题行中误写入源码的字面量 `\\n` 转义文本，恢复为正常 Compose 语句；书签数量改为主题色轻量计数胶囊。
- `ReadestReaderChrome.kt`：顶栏高度调整为 56dp，标题层级加重；底部五入口高度调整为 58dp，统一激活态主色和圆形图标底色，并增加底部短指示条。
- `ReadestReaderSettingsPanels.kt`：字体预览增加中文样例，字号快捷档扩展为 14/16/18/20/22/24sp；所有档位仍连接原有字号回调。
- 相关代码提交：`02d758585eeda31130fc9eef2207e65de1b1caa4`、`ff41e52a141c6dcc75d79c0d688be96bee3596ce`、`3b210d4feb7950d067395a6055ea8193c27eba0e`、`8cb4326a318925d55e923933be9e20a24222edce`。
- 本轮修改仅涉及 Readest 专属组件；旧 Reader、主页入口、文章页、排版页和主导航未修改。
- 新修复后的 Actions：Android APK Build #2064（提交 `3b210d4feb7950d067395a6055ea8193c27eba0e`）已启动；需等待其 Kotlin 编译/APK 结果。该运行不包含其后提交的底部指示条提交 `8cb4326`，因此最终代码仍需以最新分支头 SHA 单独验证。
- 最新代码提交 `8cb4326a318925d55e923933be9e20a24222edce` 已触发独立验证：Kotlin Compile Check #1936（run `47621930084`）与 Android APK Build #2065（run `47621930095`）均处于运行中；结果以这两个 run 最终状态为准。
- 仍未完成：真实字符范围标注、EPUB/PDF 引擎、Readest 完整播放器/mini player、侧栏拖动关闭、逐主题真机截图验收。


### 2026-12-06 书库、阅读设置与侧栏交互第二轮重构

- `ReadestLibraryScreen.kt`（提交 `d253c705c35bc751ba212f731e01a64d14e52daf`）：书库搜索栏改为常驻，减少一次点击才能搜索的操作；筛选增加“未读”，保留最近阅读/Markdown/TXT/EPUB/PDF筛选；最近阅读横向卡片加宽并调整书名/格式层级；书架主列表标题和数量层级调整。搜索仍按现有可用字段（书名/格式）匹配，作者检索未实现，不得标记完整搜索完成。
- `ReadestReaderSettingsPanels.kt`（提交 `d5daf3131c9a872e2ccf5f065442b7b7899ad0b5`）：字体预览卡片增加细描边与内边距；主题样本卡片放大并强化当前主题说明；进度面板百分比层级加强，快捷定位仍连接现有进度回调。
- `ReadestSidePanel.kt`（提交 `d2fc88399a42c39de8c407b0df5a4f4615d33565`）：增加从侧栏内容区域向右滑动关闭的手势，超过 72dp 阈值才关闭；遮罩点击和关闭按钮保持原行为。
- 本轮仍遵守保护边界：仅改 Readest 书库、设置面板、侧栏；没有修改旧 Reader、主页入口、其他页面或主导航。
- 视觉对照依据继续使用主分支 `IMG_20261206_144319.jpg` 与本手册。当前可访问仓库文件树确认截图存在；本轮尚未取得当前应用运行截图，故不宣称逐像素一致或 UI 验收通过。
- 最新代码提交 `d2fc88399a42c39de8c407b0df5a4f4615d33565` 的 Actions：Kotlin Compile Check #1942（run `47622628770`）与 Android APK Build #2071（run `47622628834`）已启动；最终状态待回查。
- 后续仍需：书库作者检索/历史/详情/真实封面与分组；阅读正文文档引擎；选区锚定工具条与标注闭环；完整 TTS Mini Player/播放器；逐状态真机截图验收。


### 2026-12-06 阅读手势与摘录归档第三轮

- 分支提交：`2430b97bf8a2e6d731d6f3774cd3bd36eac41fb2`（当前代码改动已提交；文档更新后会产生新的分支头）。
- `ReadestReaderScreen.kt`：正文左右边缘 24% 区域点击时，按当前可视高度约 88% 向前/向后移动正文；中间区域继续切换沉浸工具栏。边缘跳转后恢复工具栏，避免操作后找不到导航。
- `ReadestModels.kt`：新增按书籍 URI 隔离的摘录记录模型和 SharedPreferences JSON 持久化，包含摘录内容、文档位置、创建时间和类型。
- `ReadestReaderScreen.kt`：正文块支持长按摘录；保存时记录当前块在文档中的纵向锚点，并自动打开侧栏标注标签。
- `ReadestSidePanel.kt`：标注标签从静态空状态改为真实摘录列表，显示内容与数量，点击返回摘录所在正文位置，支持单条删除。
- 重要范围说明：本轮实现的是“整块/整段摘录”，不是手册要求的任意字符范围选区；尚无跨段落选择手柄、颜色高亮/下划线/删除线和笔记编辑闭环，因此不能标记 Annotator 完成。
- 仅修改 Readest 专属的 `ReadestReaderScreen.kt`、`ReadestModels.kt`、`ReadestSidePanel.kt` 和本进度文档；旧 Reader、主页入口、其他页面与主导航保持不变。
- 主分支参考截图 `IMG_20261206_144319.jpg` 已确认存在于仓库，但当前工具无法读取该二进制图片内容；本轮不宣称完成逐像素截图验收。
- 最新源码提交 `2430b97bf8a2e6d731d6f3774cd3bd36eac41fb2` 的 Kotlin Compile 与 APK Build 需以对应 Actions 最终结果为准。



### 2026-12-06 阅读页编译修复与底部导航收敛

- 修复提交：`1601cecd413e548271e1cb256abcc70367ecbcbe`。
- 修复原因：`ReadestDocumentBlock` 的 Compose `Box` Modifier 链末尾多出一个右括号，导致 Kotlin 在该位置报 Syntax error，并引发后续 Composable context 连锁错误。
- `ReadestReaderScreen.kt`：删除多余括号，保留现有文档块布局、选区容器和长按摘录逻辑，不改变数据格式及阅读位置存储。
- `ReadestReaderChrome.kt`：底部五入口由“图标+文字”改为与参考截图一致的紧凑图标导航，放大触控图标区域、保留无障碍 contentDescription、主题色选中底和短指示条；五个入口及其回调均保持原有功能。
- 参考主分支 `IMG_20261206_144319.jpg`：确认其展示了顶部阅读工具条、右侧笔记区、正文阅读区，以及底部目录/颜色/进度/字体/朗读图标导航和相应设置面板。本次先收敛底部导航的视觉结构；顶部工具栏、笔记面板和完整设置面板仍需逐项对照优化。
- 本轮未修改主页、Readest 主页入口、旧 Reader、文章页、排版页或其他页面。
- 上一轮最新分支头 `548d1be5196d8cbfac422f04a0f8ed8b1ce17c7f` 的 Kotlin Compile Check（run `47623922764`）和 APK Build（run `47623922729`）均失败；两者均定位到上述 `ReadestReaderScreen.kt` 语法错误。本修复提交后的新一轮 CI 必须通过后，才能确认修复有效。
- 当前底部导航视觉已按参考截图收敛，但真实字符范围标注、笔记编辑、EPUB/PDF 引擎、完整播放器及真机截图验收仍未完成。


### 2026-12-06 阅读亮度与主题面板完善

- `ReadestReaderScreen.kt`：增加按书籍保存的亮度状态，将滑杆实时映射到当前 Android Window 的 `screenBrightness`；离开阅读页时恢复进入前的窗口亮度，避免亮度设置泄漏到其他页面。
- `ReadestModels.kt`：新增独立的 Readest 亮度读取/保存方法，按书籍 URI 隔离偏好。
- `ReadestReaderSettingsPanels.kt`：阅读主题面板增加亮度滑杆与百分比反馈，主题色卡继续保留横向选择；亮度滑杆直接控制系统窗口亮度，不是仅改变装饰颜色。
- 该轮 UI 对照主分支参考截图中的亮度控制与主题色板；亮度恢复行为仍需真机切出/返回、切换书籍和系统自动亮度场景验证。
- 本轮仍只修改 Readest 专属组件和数据层，没有触碰主页入口、旧 Reader 或其他页面。
- 本轮代码提交：`b50959adf74f037c8bf5145bc3246423c164a454`、`59099ea91747cf863d3be158a2764cd20a26e98f`、`0b71f3e118891cc744aafd4d5d247714cc5aa8f8`；对应 Actions 尚待完成。


### 2026-12-14 原始格式直渲染与格式分发层调整

- 新增 `ReadestDocumentLoader.kt`，建立统一打开结果 `ReadestLoadedDocument`：同时返回阅读流内容、可用的原格式渲染内容和原格式类型。将“格式适配/阅读流转换”与“原文件渲染能力”分开，借鉴 Readest 的 DocumentLoader 分发方式。
- `ReadestLibraryPage.kt` 不再分别调用转换器、再手工拼接原版 HTML；统一经 `ReadestDocumentLoader.open()` 加载。
- MD/Markdown 保留原始源内容，并通过 Markdown 渲染器直接生成浏览器可显示的结构；HTML/HTM/XHTML 保留原始 HTML 标记交给 WebView 渲染。TXT、EPUB、DOCX、RTF、FB2、MOBI 等仍走各自现有格式适配器，不显示没有对应原版渲染器的入口。
- `ReadestReaderScreen.kt`：原版模式入口改由加载结果的 `originalFormat` 能力字段控制，不再只根据文件扩展名判断；没有原版渲染结果时不显示入口。
- `ReadestOriginalFormatView.kt`：Markdown 原版视图跟随当前阅读主题背景/文字色；修复引用块换行；列表保留缩进层级的视觉结构；HTML 原文件仍保留其自身样式。
- `install_readest_models.py` 与 `install_reader_ui.py` 均纳入新 Loader 文件，确保 Actions 从源覆盖层安装时不会漏文件。
- 本轮代码提交：`b074bb1ac53dab5a77f889a6c717695e32586b94`、`cc6d7ca644cec713a46e265fed9a884f14e69334`、`952ca7bee3231470e759ed035c4f1de23cad0dc9`、`0c226bb796c5824de80873f11bdb97ebd23d31ed`、`ea7198dd26ea89aade8e3c12d2fb85dcc4c0a3ac`、`2fed5c9b9f5156fdeac08d5ffc7a9fcd951fb828`、`f2655b69d9749267310eff5920ca289ec65c12d4`。
- 当前仅完成源码修改与安装脚本接线；Kotlin 编译、APK 构建和真机原版渲染验收尚未确认。不能将本轮标记为构建通过。


### 2026-12-14 阅读侧栏四功能整合

- `ReadestSidePanel.kt`：侧栏底部导航由目录/标注/书签扩展为目录/标注/书签/搜索，四项在同一个侧栏内切换。
- 搜索页直接使用当前书籍解析后的正文行数据，支持不区分大小写的全文关键词匹配，显示匹配段落、所属章节和行位置；点击结果关闭侧栏并跳转到正文对应行。不是只搜索目录标题，也不是静态演示结果。
- 标注列表新增编辑笔记入口，继续支持点击定位和删除；编辑保存时保留原标注的位置锚点，避免只改笔记却把标注移动到当前阅读位置。
- `ReadestReaderScreen.kt`：将当前书籍正文行传入侧栏搜索，并将搜索结果跳转接入现有文档行定位逻辑；标注编辑接入现有笔记对话框和本地持久化。
- 仍需在本次提交对应的 GitHub Actions 中验证 Kotlin 编译与 APK 构建；搜索结果的长文性能、跨格式全文覆盖范围，以及 EPUB/PDF 真机定位准确度需继续设备验收。
- 本轮仅修改独立 Readest 的侧栏、阅读页和本进度文档，不修改旧 Reader、主页入口或其他业务页面。

### 2026-12-14 手机版目录侧栏对照 Readest 调整

- 对照上游 Readest 手机版 `SideBar`、`Content`、`TabNavigation`、`TOCView`、`BooknoteView`、`SearchBar` 与 `SearchOptions` 的实现结构。
- `ReadestSidePanel.kt`：侧栏从原先 88% 宽的左侧抽屉改为手机端全宽阅读侧栏，顶部改为双侧圆角并增加拖动提示条；四个底部标签继续统一切换目录、标注、书签、搜索。
- 标注页新增关键词过滤，以及“全部 / 仅笔记”筛选；筛选在当前书籍真实标注数据上执行，仍保留定位、编辑笔记、删除操作。
- 书内搜索新增“整词 / 正则 / 区分大小写”选项；仍基于当前文档解析出的正文行生成结果，并沿用既有行定位回调。无效正则表达式不会导致阅读页崩溃，而是显示无匹配结果。
- 本次只修改 Readest 独立侧栏源码；旧 Reader、主页入口及其他业务页面未修改。
- 本轮源码已提交；Kotlin 编译、APK 构建和真机交互尚未验证。书签重命名、PDF 目录缩略图、注释按章节分组及完整注释样式/颜色筛选仍未完成，不能标记为完整复刻。

### 2026-12-14 手机版目录侧栏结构纠偏

- 纠正上一轮侧栏结构偏离上游的问题：Readest 手机版底部导航实际为目录、标注、书签三个入口；书内搜索由顶部 Header 搜索按钮打开，不属于底部第四个 Tab。
- `ReadestSidePanel.kt`：顶部改为返回与搜索操作；新增独立书籍信息卡片区域（当前 Android 版本尚无可用的 Book 封面/作者元数据，因此使用中性书籍图标和真实书名，不伪造封面或作者）；内容区与底部导航分离；底部恢复三个纯图标导航入口。
- 搜索功能仍保留为独立内容视图，由顶部搜索图标进入；原有全文匹配、整词、正则、区分大小写、结果点击定位能力保留。
- 本次提交：`63ade5c4661c1549bd7dbce82c5bc3a8aa2a4c4e`。
- 本轮是结构纠偏，不代表已完成 Readest 全量复刻：目录当前仍基于本地标题列表，尚未具备上游的当前阅读位置专用行、PDF 页面缩略图和虚拟列表；标注/书签尚未按真实 TOC CFI 分组；顶部菜单、书籍真实封面/作者和完整 SearchBar 选项布局仍有差异。
- Kotlin Compile、APK Build 与真机截图尚待本次提交对应 Actions 验证；不得以此前提交构建成功代替本次提交验证。


## 2026-12-14 目录侧栏第二轮完善
- 在目录列表上方增加固定的“当前阅读位置”入口，显示当前章节和阅读百分比；点击返回阅读器当前位置。
- 将标注和书签根据其保存的阅读位置映射到最近章节，并按目录章节顺序分组展示。
- 分组使用现有章节测量坐标，不改动书签/标注存储结构，不迁移用户数据。
- PDF 缩略图、标注类型筛选、搜索附近词/匹配变音符号等仍需后续实现；本轮不虚构 PDF 页缩略图数据。


## 2026-12-14 目录搜索面板第二轮完善
- 搜索范围增加“全书 / 当前章节”，当前章节边界根据阅读器当前章节及目录条目计算。
- 搜索模式改为互斥选择：包含、整词、正则、附近词；附近词提供 5 / 10 / 20 / 50 个词间隔选项。
- 增加区分大小写、区分变音符号开关；默认忽略大小写与变音符号。
- 搜索结果按章节归组，章节标题可折叠，并显示该章节命中数量；结果点击后仍调用原有行定位回调。
- 修复目录“当前阅读位置”百分比字符串插值，确保显示真实百分比而不是原始表达式。
- 搜索仍基于当前阅读器提供的文本行数据执行；尚未接入上游 Readest 的 CFI 级搜索索引、逐词高亮和附近词语义分析，不能视为上游搜索引擎的完整移植。


## 2026-12-14 目录侧栏标注筛选补充
- 标注工具区保留“全部 / 仅笔记”筛选，并增加按标注样式筛选。
- 从当前书籍已有标注动态读取颜色选项，点击色点即可排除或恢复该颜色；不预设不存在的标注颜色。
- 增加重置入口，清空笔记、样式和颜色筛选条件。
- PDF 仍未接入阅读器固定版式渲染器；当前导入解析器明确拒绝 PDF，因此本轮不伪造 PDF 目录缩略图。
