# 管理端小程序广告富文本保存自动适配

- 日期：2026-06-29
- 影响端：后端管理平台、hkp-admin、小程序、hkp-mp
- 类型：行为修复 / 无新增路径 / 富文本展示适配
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

管理端编辑小程序广告时，富文本编辑器保存的 `richText/richTextHtml` 原样写入 `admin_mini_program_ad.rich_text`。当内容包含桌面宽度表格、图片、`white-space: nowrap` 或固定宽度样式时，小程序 `rich-text` 渲染会横向溢出，出现图片和文字不适配屏幕的问题。

## 变更

- 管理端广告新增/编辑保存时，后端会在写库前自动适配富文本。
- 后端会为富文本外层增加 `data-hkp-mini-program-fit="true"` 包裹容器，限制 `width/max-width`、`box-sizing`、横向溢出和文本换行。
- 后端会为图片、视频、iframe 增加 `max-width: 100%`、`height: auto`、`display: block` 等内联样式。
- 后端会为表格增加 `width: 100%`、`table-layout: fixed`，为单元格和文本块增加自动换行样式。
- 适配逻辑幂等，重复保存不会反复叠加外层容器。

## 前端影响

- 管理端和小程序端接口路径、请求字段、响应字段均不变。
- hkp-admin 继续提交 `richText` 或 `richTextHtml` 即可，后端保存时自动处理。
- 小程序继续读取 `/api/bff/content/mini-program/ads`、`/api/bff/content/mini-program/slots/{slotCode}/ads`、`/api/bff/content/mini-program/ads/{id}` 中的富文本字段即可。
- 已经存在于数据库中的旧富文本不会被批量改写；发布后重新保存对应广告内容，才会写入适配后的富文本。

## 验证

- `mvn -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- 新增 `MiniProgramAdRepositoryTest#upsertAdShouldAdaptRichTextForMiniProgramBeforeSaving`，验证保存入库前富文本已自动加小程序尺寸适配样式。
- 新增 `MiniProgramRichTextAdapterTest#adaptShouldBeIdempotentWhenSavedRepeatedly`，验证重复保存不会重复叠加外层容器。
- 由于仓库既有测试源存在缺类/签名问题，`mvn ... test` 在 `testCompile` 阶段被旧测试阻断；本次两个新增测试已通过单独编译并用 JUnit Platform Launcher 运行，结果为 `2 tests successful`。
