# 小程序广告名称与展示标题分离

## 基本信息

- 日期：2026-07-15
- 分支：`fix/mini-program-ad-name-title-20260715`
- 发布环境：UAT
- 影响端：小程序、后端管理平台
- 变更类型：字段变更、数据库迁移

## 变更摘要

广告运营名称 `adName` 与端侧展示标题 `title` 改为独立存储和返回，避免后台配置时相互覆盖。

## 涉及接口

| 方法 | Path | 变更后 | 前端动作 |
| --- | --- | --- | --- |
| POST/PUT | `/api/admin-config/content/mini-program/ads/**` | `adName` 必填，`title` 可为空，分别保存 | 表单分别提交两个字段 |
| GET | `/api/bff/content/mini-program/ads` | 每条广告新增 `adName`，保留 `title/subTitle/subtitle` | 可读取运营名称；展示继续使用 `title` |
| GET | `/api/bff/content/mini-program/slots/{slotCode}/ads` | 同上 | 同上 |
| GET | `/api/bff/content/mini-program/ads/{id}` | 同上 | 同上 |

## 兼容与发布

- 历史记录迁移时以原 `title` 回填空 `ad_name`，不改写原展示标题。
- 小程序现有 `title` 展示与兼容兜底不变。
- UAT 按 `admin-config`、`menu`、`bff` 顺序发布；发布后分别验证只改名称、只改标题和三条 BFF 读取接口。
