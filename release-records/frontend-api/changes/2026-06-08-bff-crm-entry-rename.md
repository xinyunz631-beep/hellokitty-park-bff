# BFF CRM 会员功能入口命名调整

## 背景

小程序会员 CRM 入口必须由 BFF 暴露，member-service 只保留内部服务接口；同时项目里不再使用阶段性命名，对前端统一改成“会员功能入口”。

## 变更范围

| 接口 | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- |
| 小程序官方商城入口 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/mall` | 改新路径 |
| 小程序领券中心 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/coupons` | 改新路径 |
| 小程序兑换专区 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/exchanges` | 改新路径 |
| 小程序酒店服务 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/hotels` | 改新路径 |
| 小程序服务工具 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/services` | 改新路径 |
| 小程序入口详情 | 旧会员功能入口路径 | `GET /api/bff/crm/entries/items/{itemNo}` | 改新路径 |
| 管理后台入口配置 | 旧会员功能入口配置路径 | `/api/admin-config/crm/entries/items/**` | 管理后台接口和权限码同步改名 |

## 请求和响应

- 鉴权不变：小程序 BFF 接口仍要求 `Authorization: Bearer <accessToken>`；写接口仍按原签名规则。
- BFF 内部读取 admin-config 的会员功能入口配置只放行 GET；管理端 POST/DELETE 仍要求控制台 token 和 API 权限。
- 响应字段不变：模型名使用 `CrmEntryConfigItemView`，字段仍为 `itemNo/itemType/itemName/subtitle/imageUrl/linkType/linkTarget/priceCent/pointsCost/stockAvailable/badgeText/tagText/sortOrder/status` 等。
- 管理端保存请求模型使用 `CrmEntryConfigItemUpsertRequest`，字段和必填规则不变。
- 会员资料、地址、会员码、老会员绑定继续走 `/api/bff/crm/**`，BFF 从 token 内部转换会员身份，前端不传 openId、memberId、externalUserId。

## 验证

- 本地执行 `mvn -q -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service -am test` 通过。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 admin-config、BFF；admin-config 和 BFF health 均为 `UP`。
- UAT 库已按 V13 迁移把 `crm_p1_config_item` 切换为 `crm_entry_config_item`，旧 P1 权限为 0，新 `CRM_ENTRY_ITEM` 权限为 7。
- UAT `GET /api/admin-config/crm/entries/items/active?itemType=COUPON` 返回 200；匿名 `POST /api/admin-config/crm/entries/items` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`；匿名 `GET /api/bff/crm/entries/coupons` 返回 `401 AUTH_TOKEN_MISSING`。
