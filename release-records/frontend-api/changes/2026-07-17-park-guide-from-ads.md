# 乐园导览接口改为优先读广告位

日期：2026-07-17

## 变更说明

`GET /api/bff/content/mini-program/park-guide` 响应形状不变，小程序无需改动。

数据来源优先级：

1. 小程序广告：`page_code=park_guide`、`slot_code=park_guide`、启用且在有效期内
2. 兼容回退：原 CMS `admin_system_config` / `resourceType=parkGuide`

导览主图识别：广告 `content.placement=导览地图`，或广告名称/标题含「导览地图」「乐园导览」。

控台配置入口：体验运营 → 小程序广告投放 → 页面「乐园导览」→ 资源位「乐园导览」。
