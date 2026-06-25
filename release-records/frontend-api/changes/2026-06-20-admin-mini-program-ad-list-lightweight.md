# 管理端小程序广告列表轻量化

## 背景

- 管理端“小程序广告 > 广告投放”页面会读取页面、资源位、广告分页和当前页面聚合数据。
- 当前 `index` 页面存在单条约 243KB 的富文本广告，列表和后台聚合同时返回 `richText` 与 `richTextHtml`，导致广告投放页首屏传输体积超过 500KB。

## 变更

- `GET /api/content/mini-program/ads` 分页列表不再查询完整 `rich_text`。
- `GET /api/content/mini-program/ads?pagecode=index` 的后台聚合响应不再返回完整 `richText/richTextHtml`。
- `GET /api/content/mini-program/ads/{id}` 详情接口保持完整字段，用于编辑、复制和详情弹窗。
- `admin-config` 开启 JSON 响应压缩。

## 前端影响

- hkp-admin 广告列表、当前页聚合只用于表格展示，应按轻量响应处理。
- 编辑、复制、详情需要先调用 `GET /api/content/mini-program/ads/{id}` 获取完整富文本。
- 已配套调整 hkp-admin：页面编码未初始化时不再发起全量广告列表请求；编辑/复制前补拉详情。

## 验证

- 修改前 UAT `GET /api/admin-config/content/mini-program/ads?pagecode=index` 返回约 533KB，服务端耗时约 14-23ms，慢点主要在传输体积。
- 本地 `git diff --check` 已通过。
- 本地 admin-config compile 被工作区既有 Marketing 未提交改动阻断；本次提交不包含这些文件，发布以远端干净分支构建为准。
