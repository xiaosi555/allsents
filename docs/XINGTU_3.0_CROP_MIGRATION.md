# 醒图 3.0 图片裁剪迁移说明

## 目标
将 `xiaosi555/photo` 安卓版的裁剪能力移植到 `allsents` 的独立醒图 3.0 编辑器「图片 → 裁剪」二级面板。只扩展醒图 3.0，不修改原醒图、秀米、普通排版及 photo 源项目。

## 来源实现
- `android/app/src/main/java/com/taoo/xiutu/tools/crop/Crop.kt`
  - `CropAspect`、`CropRect`、`CropParams`、`CropOp`
  - 旋转/翻转/拉直矩阵与最终像素裁剪
- `android/app/src/main/java/com/taoo/xiutu/tools/crop/CropSession.kt`
  - 裁剪框绘制、框外压暗、三分辅助线、四角控制点
  - 拖动/缩放手势、比例锁定、旋转、翻转、拉直与重置面板

## 目标功能
1. 比例：自由、原始、1:1、3:4、4:3、9:16、16:9、2:3、3:2。
2. 画布：图像完整预览；框外压暗；三分线；四角与边缘控制点。
3. 手势：移动裁剪框、拖动边/角调整范围；固定比例时保持比例；限制在图像边界内。
4. 变换：顺时针 90°、水平翻转、垂直翻转、-30° 至 +30° 拉直。
5. 操作：重置、取消回滚、确认应用；裁剪结果生成新的本地素材资源，不覆盖原始素材。
6. 状态：预览即时更新；确认后替换当前选中图片并写入撤销历史；取消恢复进入裁剪前的画布状态。

## 移植边界与适配
- 不直接复制 `CropSession : ToolSession(EditorModel)` 的上层会话依赖，因为 photo 的 `EditorModel/ToolSession` 与 allsents 的 WebView + Compose Bridge 编辑器并非同一状态模型。
- 保留并移植 `CropParams` 的矩阵/像素处理算法；将 `CropSession.Canvas/Panel` 改造成醒图 3.0 独立 Compose 裁剪视图，输入当前选中图片 Bitmap 与裁剪状态。
- 图片来源必须解析当前选中图片对应的本地 `MediaAsset`；远程图片/非本地资源应明确提示，不得伪装成可导出像素裁剪。
- 结果保存到文章素材目录，创建新 `MediaAsset`，通过现有图片替换 Bridge 更新画布。
- 裁剪面板沿用醒图 3.0 现有非模态底部面板规则（200–400dp）；不新增独立 Activity，不破坏 8 个一级分类。
- 继续使用项目已有的对象选择、保存、撤销/重做机制，避免另建一套互不一致的历史状态。

## 实施顺序
- CROP-A：移植纯裁剪数据模型与像素算法，适配包名、EditOp 依赖和高分辨率内存保护。当前已完成模型首版，待编译检查及边界测试。
- CROP-B：独立 Compose 裁剪画布首版已新增：完整图像预览、框外压暗、三分辅助线、角/边/框内拖动、归一化裁剪框更新与可选固定比例角点约束；已接入两个 Android 工作流的源码安装步骤。尚未接入 3.0 图片→裁剪 UI，旋转/翻转/拉直控制仍需与裁剪状态联动。
- CROP-C：接入醒图 3.0 图片 → 裁剪面板、当前选中图片与本地素材解析。
- CROP-D：已提交首版：取消只关闭裁剪界面、不写文件；确认从受限采样的原图解码，归一化 EXIF 方向后执行矩阵变换和像素裁剪，写入新文件，新增 `MediaAsset`，调用现有 `replaceSelectedImage()` Bridge。撤销/重做及异常时临时文件清理仍待验收。
- CROP-E：自动化静态检查、Kotlin 编译、APK 构建；设备验收裁剪手势、方向、比例、原图保留和取消回滚。

## 验收约束
- 不得把代码复制或 Kotlin 编译通过当作功能验收。
- 必须检查 EXIF 方向、高分辨率图片、边界裁剪、极窄/极宽比例、旋转后比例、翻转后坐标、连续拖动、取消与撤销。
- 未完成设备验证前，状态只能标记为代码完成待检查或构建通过，不得标记真机验收通过。

## 状态
- 来源仓库与 Android 裁剪模块：已定位并读取。
- 移植适配方案：已明确。
- CROP-A：第一版纯 Kotlin 裁剪参数/矩阵/像素裁剪模型已写入 `native-overlay/app/src/main/java/com/shiwanju/app/ui/v3/crop/XingtuCropParams.kt`；尚未完成算法边界测试及 EXIF/大图内存验证。
- CROP-B：Compose 裁剪画布首版已写入 `native-overlay/app/src/main/java/com/shiwanju/app/ui/v3/crop/XingtuCropCanvas.kt`，并新增 `install_xingtu_v3_crop_canvas.py` 安装到构建源码树；等待 Kotlin 编译检查。当前组件尚未被 V3 图片面板调用。
- CROP-C：未完成（需接入当前选中图片、本地素材解析及图片→裁剪面板）。
- CROP-D：未完成（需接入确认/取消、生成新素材、替换图片与撤销历史）。
- CROP-E：未开始。


## CROP-B 首轮实现记录（2026-11-29）

- 新增 `XingtuCropCanvas.kt`：按可用画布区域等比完整显示输入 Bitmap；裁剪框外压暗；绘制三分辅助线和四角高亮；支持拖动整个裁剪框、四边和四角；拖动结果以归一化坐标回调，不直接修改源 Bitmap。
- 新增 `install_xingtu_v3_crop_canvas.py`，将 Compose 文件复制到构建时生成的 `ui/v3/crop` 包目录；已加入 `android-compile-check.yml` 与手动 APK 工作流，位于 Stage F 后执行。
- 相关提交：`dfa06c50`（画布组件）、`51529215`（安装脚本）、`89220190`（compile-check 工作流）、`0af685e1`（APK 工作流）。
- 本次没有构建 APK。组件尚未被图片面板实际调用；CROP-C/D 未完成。编译结果需以新工作流的 Kotlin 编译步骤为准。

- 后续加固：预览和导出均按 EXIF 方向归一化；锁定比例支持角点及边缘拖动；输出先写临时文件，成功后原子改名，失败清理临时文件。以上代码尚待 Kotlin CI 验证。
