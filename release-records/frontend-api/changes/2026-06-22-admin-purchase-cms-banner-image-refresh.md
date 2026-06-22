# 购票页 CMS Banner 图片地址刷新

日期：2026-06-22

## 影响范围

- 管理端 CMS 资源位：
  - `GET /api/admin-config/cms/resources`
  - `GET /api/admin-config/cms/resources/active`
- 小程序购票首页：
  - `GET /api/bff/cms/resources?sceneType=TICKET&pageCode=PURCHASE_HOME`

## 变更内容

- 新增 Flyway 迁移 `V51__refresh_purchase_cms_banner_images.sql`。
- 把购票页 `PURCHASE_HOME` 下三张 Banner 的 `image_url/mobile_image_url` 刷回可访问图片：
  - `PURCHASE_BANNER_01` -> `ticket_family.jpg`
  - `PURCHASE_BANNER_02` -> `ticket_child.jpg`
  - `PURCHASE_BANNER_03` -> `ticket_adult.jpg`

## 前端影响

- `hkp-mp` 购票页 Banner 不再落到坏链图片。
- `hkp-admin` CMS 资源位回查时能直接看到和小程序一致的可访问地址。

## 接口与鉴权

- 不新增接口。
- 继续沿用现有管理端和小程序登录态鉴权。

## UAT 发布验证

- 2026-06-22 已通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-1b48fb5-cb62172-838c141` 发布 `admin-config,bff,order,member`。
- 外部 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/cms/resources/active?sceneType=TICKET&pageCode=PURCHASE_HOME` 返回 `200`，`X-Trace-Id=a1a37d8114e04bf691fd242646cf6ab0`，当前活动态已回读：
  - `PURCHASE_BANNER_01 -> /ng/ticket/mock-20260610/ticket_family.jpg`
  - `PURCHASE_BANNER_02 -> /ng/ticket/mock-20260610/ticket_child.jpg`
- 外部 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/cms/resources?sceneType=TICKET&pageCode=PURCHASE_HOME` 返回 `200`，`X-Trace-Id=12315b1e90694f1295ade6ade5962d13`，全量资源位中：
  - `PURCHASE_BANNER_01`、`PURCHASE_BANNER_02` 已刷新到新图地址
  - `PURCHASE_BANNER_03` 仍为 `status=DISABLED`，且 URL 还是旧的 `https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg`
- 当前前台活动 Banner 展示链路已回到可访问图片，但如果后续重新启用 `PURCHASE_BANNER_03`，仍需要后端补齐这条数据。
