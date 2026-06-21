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

## 发布说明

- 当前只补迁移脚本。
- 待随本次 `admin-config` 发布到 UAT 后，再补回 Banner 回查和前台展示证据。
