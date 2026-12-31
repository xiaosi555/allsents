#!/usr/bin/env python3
"""Apply supplied five SVG icons after all editor behavior patches."""
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
EDITOR = ROOT / "source/ShiWanJu-Android/app/src/main/java/com/shiwanju/app/ui/ArticleEditorScreen.kt"
ERROR = ROOT / "article_default_nav_icons_error.txt"
s = EDITOR.read_text(encoding="utf-8")

def fail(message):
    ERROR.write_text(message + "\\n", encoding="utf-8")
    raise SystemExit(message)

if "private fun articleBottomIcon(" not in s:
    import_anchor = "import androidx.compose.ui.graphics.Color\\n"
    if import_anchor not in s:
        fail("Color import anchor missing")
    s = s.replace(import_anchor, import_anchor + "import androidx.compose.ui.graphics.SolidColor\\nimport androidx.compose.ui.graphics.vector.ImageVector\\nimport androidx.compose.ui.graphics.vector.PathParser\\n", 1)
    marker = "private val templateSubPanels = setOf(EditorPanel.TITLE, EditorPanel.CARD, EditorPanel.IMAGE, EditorPanel.LAYOUT, EditorPanel.SVG, EditorPanel.COMPONENT)\\n"
    if marker not in s:
        fail("templateSubPanels anchor missing")
    s = s.replace(marker, marker + "private fun articleBottomIcon(name: String, paths: List<String>): ImageVector =\n    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp,\n        viewportWidth = 1024f, viewportHeight = 1024f).apply {\n        paths.forEach { data ->\n            addPath(pathData = PathParser().parsePathString(data).toNodes(),\n                fill = SolidColor(Color.Black))\n        }\n    }.build()\n\nprivate val articleTextNavIcon = articleBottomIcon(\"ArticleText\", listOf(\n    \"M70.592 888.32L444.16 108.032C457.408 80.32 477.12 64 510.08 64h5.248c31.616 0 52.672 16.32 64.512 43.968l373.632 779.136c17.472 36.48 12.608 65.28-14.656 72.896-27.264 7.552-44.352-16.32-53.568-36.48L776.96 704H246.848l-106.88 219.52c-9.152 21.376-27.52 44.032-54.336 36.48-26.752-7.552-34.176-32-15.04-71.68zM275.328 640H748.8L522.752 151.04c-4.032-4.608-7.616-6.976-10.688-7.168-3.072-0.192-6.528 1.792-10.24 5.824L275.264 640z\"\n))\nprivate val articleImageNavIcon = articleBottomIcon(\"ArticleImage\", listOf(\n    \"M938.666667 553.92V768c0 64.8-52.533333 117.333333-117.333334 117.333333H202.666667c-64.8 0-117.333333-52.533333-117.333334-117.333333V256c0-64.8 52.533333-117.333333 117.333334-117.333333h618.666666c64.8 0 117.333333 52.533333 117.333334 117.333333v297.92z m-64-74.624V256a53.333333 53.333333 0 0 0-53.333334-53.333333H202.666667a53.333333 53.333333 0 0 0-53.333334 53.333333v344.48A290.090667 290.090667 0 0 1 192 597.333333a286.88 286.88 0 0 1 183.296 65.845334C427.029333 528.384 556.906667 437.333333 704 437.333333c65.706667 0 126.997333 16.778667 170.666667 41.962667z m0 82.24c-5.333333-8.32-21.130667-21.653333-43.648-32.917333C796.768 511.488 753.045333 501.333333 704 501.333333c-121.770667 0-229.130667 76.266667-270.432 188.693334-2.730667 7.445333-7.402667 20.32-13.994667 38.581333-7.68 21.301333-34.453333 28.106667-51.370666 13.056-16.437333-14.634667-28.554667-25.066667-36.138667-31.146667A222.890667 222.890667 0 0 0 192 661.333333c-14.464 0-28.725333 1.365333-42.666667 4.053334V768a53.333333 0 0 0 53.333334 53.333333h618.666666a53.333333 53.333333 0 0 0 53.333334-53.333333V561.525333zM320 480a96 96 0 1 1 0-192 96 96 0 0 1 0 192z m0-64a32 32 0 1 0 0-64 32 32 0 0 0 0 64z\"\n))\nprivate val articleLayerNavIcon = articleBottomIcon(\"ArticleLayer\", listOf(\n    \"M362.112 102.016C426.048 72.448 467.392 53.376 512 53.376c44.608 0 85.952 19.072 149.888 48.64l82.048 37.952c53.824 24.896 97.6 45.12 127.552 64.64 29.952 19.52 56.512 44.992 56.512 83.392s-26.56 63.872-56.512 83.392c-30.016 19.584-73.728 39.744-127.552 64.64l-82.048 37.952c-63.936 29.568-105.28 48.64-149.888 48.64-44.608 0-85.952-19.072-149.888-48.64l-82.048-37.952c-53.888-24.896-97.6-45.056-127.552-64.64C122.56 351.872 96 326.4 96 288s26.56-63.872 56.512-83.392c29.952-19.52 73.664-39.744 127.552-64.64l82.048-37.952zM196.096 656.768a43.392 43.392 0 0 1-6.656 59.968 42.176 42.176 0 0 0-9.728 10.112c-0.576 0.96-0.512 1.152-0.512 1.28v0.512c0.064 0.128 0.384 0.96 1.6 2.56 2.688 3.52 8.448 9.152 20.224 16.896 24.192 16 61.76 33.6 117.632 59.776l70.912 33.152c72.192 33.728 97.024 44.288 122.432 44.288s50.24-10.56 122.432-44.352l70.912-33.088c55.872-26.176 93.44-43.84 117.632-59.776 11.776-7.744 17.536-13.376 20.224-16.896 1.216-1.6 1.472-2.432 1.536-2.56l0.064-0.384v-0.128c0-0.128 0-0.32-0.512-1.28a42.048 42.048 0 0 0-9.728-10.112 43.392 43.392 0 0 1-6.656-59.968 40.96 40.96 0 0 1 58.496-6.784c22.272 18.24 41.6 43.328 41.6 78.272 0 44.16-30.336 72.064-60.032 91.648-29.888 19.648-73.024 39.872-124.928 64.128l-82.112 38.336c-60.928 28.544-103.168 48.32-148.928 48.32-45.76 0-88-19.84-148.928-48.32l-82.048-38.4c-51.904-24.192-95.104-44.416-124.928-64-29.76-19.648-60.096-47.616-60.096-91.712 0-34.944 19.264-60.032 41.6-78.272a40.96 40.96 0 0 1 58.496 6.784z\",\n    \"M189.44 497.92a43.392 43.392 0 0 0 6.656-59.904 40.96 40.96 0 0 0-58.496-6.784c-22.336 18.176-41.6 43.264-41.6 78.208 0 44.16 30.336 72.128 60.096 91.712 29.824 19.648 72.96 39.808 124.928 64.064l82.048 38.4c60.928 28.48 103.168 48.256 148.928 48.256 45.76 0 88-19.776 148.928-48.32l82.048-38.336c51.904-24.256 95.104-44.416 124.992-64.064 29.696-19.584 60.032-47.552 60.032-91.712 0-34.944-19.328-60.032-41.6-78.208a40.96 40.96 0 0 0-58.496 6.784 43.392 43.392 0 0 0 6.656 59.904c6.208 5.12 8.768 8.512 9.728 10.112 0.512 0.96 0.512 1.216 0.512 1.344v0.512c-0.128 0.128-0.384 0.96-1.6 2.56a82.752 82.752 0 0 1-20.224 16.896c-24.192 15.936-61.76 33.6-117.632 59.712l-70.912 33.152c-72.192 33.728-97.024 44.352-122.432 44.352s-50.24-10.624-122.432-44.352L318.72 589.056c-55.872-26.112-93.44-43.776-117.632-59.712a82.56 82.56 0 0 1-20.224-16.96 10.368 10.368 0 0 1-1.536-2.56L179.2 509.44v-0.064c0-0.128 0-0.384 0.512-1.28a42.048 42.048 0 0 1 9.728-10.176z\"\n))\nprivate val articleFavoriteNavIcon = articleBottomIcon(\"ArticleFavorite\", listOf(\n    \"M1019.109859 384c-11.286261-32.01113-39.713391-55.05113-74.195478-60.126609L701.69212 288.233739l-105.627826-216.019478c-15.270957-31.276522-48.261565-51.489391-84.057043-51.489391-35.706435 0-68.652522 20.21287-83.968 51.489391l-105.672348 216.041739L79.166902 323.940174c-34.504348 4.964174-62.953739 27.981913-74.24 60.17113-11.264 32.50087-2.871652 67.806609 21.882435 92.137739l178.509913 175.638261-41.405217 243.378087c-5.810087 33.925565 9.282783 68.719304 38.555826 88.687304 28.627478 19.255652 67.005217 21.370435 97.836522 5.164522l211.745391-112.39513 211.878957 112.417391c13.712696 7.234783 29.094957 11.063652 44.521739 11.063652 19.010783 0 37.420522-5.609739 53.337043-16.317217 29.139478-19.878957 44.210087-54.650435 38.4-88.576l-41.382957-243.400348 178.532174-175.638261C1022.048294 451.917913 1030.440641 416.589913 1019.109859 384zM966.062207 444.527304l-195.094261 191.955478 45.278609 266.329043c2.938435 17.096348-4.585739 34.05913-19.478261 44.232348-15.248696 10.24-35.817739 11.330783-52.045913 2.782609L512.00725 826.323478l-232.537043 123.436522c-16.406261 8.637217-36.997565 7.479652-52.045913-2.671304-15.048348-10.262261-22.572522-27.247304-19.634087-44.343652l45.30087-266.284522-195.072-191.955478c-12.377043-12.154435-16.606609-29.718261-11.063652-45.723826 5.765565-16.384 20.524522-28.182261 38.622609-30.786783l266.48487-39.112348 115.97913-237.122783c7.880348-16.11687 25.154783-26.534957 43.987478-26.534957 18.899478 0 36.173913 10.395826 44.054261 26.512696l115.95687 237.122783 266.418087 39.023304c18.075826 2.671304 32.901565 14.514087 38.64487 30.809043C982.668815 414.786783 978.43925 432.328348 966.062207 444.527304zM509.046555 376.898783c-45.590261 0-82.320696 13.913043-109.122783 41.316174-44.744348 45.746087-43.78713 112.194783-43.720348 115.021913 0.26713 12.109913 10.173217 21.726609 22.238609 21.726609 0.133565 0 0.289391 0 0.422957 0 12.265739-0.222609 22.016-10.373565 21.837913-22.639304 0-0.512-0.400696-51.066435 31.254261-83.18887 18.098087-18.387478 44.054261-27.692522 77.06713-27.692522 12.288 0 22.26087-9.97287 22.26087-22.26087S521.334555 376.898783 509.046555 376.898783z\"\n))\nprivate val articleCanvasNavIcon = articleBottomIcon(\"ArticleCanvas\", listOf(\n    \"M160.64 652.608v187.264c0 12.864 10.432 23.36 23.36 23.36h196.224v81.28H184a104.64 104.64 0 0 1-104.64-104.64v-187.264h81.28z m784 0v187.264c0 57.792-46.848 104.64-104.64 104.64h-196.224v-81.28h196.224a23.36 23.36 0 0 0 23.36-23.36v-187.264h81.28zM624 312a32 32 0 0 1 32 32v24h24a32 32 0 0 1 0 64h-24v160h24a32 32 0 0 1 0 64h-24v24a32 32 0 0 1-64 0v-24h-160v24a32 32 0 0 1-64 0v-24h-24a32 32 0 0 1 0-64h24v-160h-24a32 32 0 0 1 0-64h24v-24a32 32 0 0 1 64 0v24h160v-24a32 32 0 0 1 32-32z m-32 120h-160v160h160v-160zM380.16 79.36v81.28H184.064a23.36 23.36 0 0 0-23.36 23.36v187.264H79.36V184c0-57.792 46.848-104.64 104.64-104.64h196.224z m459.648 0c57.792 0 104.64 46.848 104.64 104.64v187.264h-81.28V184a23.36 23.36 0 0 0-23.36-23.36h-196.224V79.36h196.224z\"\n))" + "\\n\\n", 1)

old_items = "EditorPanel.values().filterNot { it in templateSubPanels || it == EditorPanel.TEXT2 }.forEach { panel ->"
new_items = "listOf(EditorPanel.TEXT, EditorPanel.IMAGE, EditorPanel.LAYER, EditorPanel.STYLE, EditorPanel.CANVAS).forEach { panel ->"
if new_items not in s:
    count = s.count(old_items)
    if count != 1:
        fail(f"default navigation list anchor expected once, found {count}")
    s = s.replace(old_items, new_items, 1)

pattern = re.compile(r"""\\{\\s*Text\\(\\s*panel\\.label,[\\s\\S]*?maxLines\\s*=\\s*1\\s*\\)\\s*\\}""")
if "Icon(imageVector = navIcon" not in s:
    replacement = """{
                                val navIcon = when (panel) {
                                    EditorPanel.TEXT -> articleTextNavIcon
                                    EditorPanel.IMAGE -> articleImageNavIcon
                                    EditorPanel.LAYER -> articleLayerNavIcon
                                    EditorPanel.STYLE -> articleFavoriteNavIcon
                                    else -> articleCanvasNavIcon
                                }
                                val navColor = if (activePanel == panel && (showToolPopup || showCanvasPopup)) AppColors.MyText else AppColors.MyHint
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Icon(imageVector = navIcon, contentDescription = panel.label,
                                        modifier = Modifier.size(22.dp), tint = navColor)
                                    Text(panel.label, color = navColor, fontSize = 11.sp,
                                        fontWeight = if (activePanel == panel) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1)
                                }
                            }"""
    s, n = pattern.subn(lambda _: replacement, s, count=1)
    if n != 1:
        fail(f"default dock label content expected once, found {n}")

s = s.replace("Modifier.fillMaxWidth().height(50.dp)\\n                        .background(AppColors.MyCard)", "Modifier.fillMaxWidth().height(56.dp)\\n                        .background(AppColors.MyCard)", 1)
EDITOR.write_text(s, encoding="utf-8")
print("Installed five supplied SVG icons on ArticleEditorScreen default dock.")
