# 票务商品 classifyName 保存兼容旧管理端

## 基本信息

- 日期：2026-07-20
- 影响端：后端管理平台、hkp-admin
- 变更类型：请求必填性放宽 / 保存兼容
- 关联：`2026-07-20-ticket-classify-name.md`

## 变更摘要

管理端年票/票务商品保存时，旧版表单尚未提交 `classifyName`，触发 `@NotBlank` 校验失败（`classifyName 不能为空`）。

本轮调整：

1. `TicketProductUpsertRequest.classifyName` 去掉 Bean Validation `@NotBlank`。
2. 保存时：请求有值用请求值；更新且未传则保留库内原值；新建未传则按 `productType/categorySection` 种子（年卡/套票/快速通/标准门票）。
3. 发布前仍强制非空，缺名称返回 `ADMIN_TICKET_CLASSIFY_NAME_MISSING`。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| POST/PUT | `/api/admin-config/ticket/products**` | `classifyName` 保存兼容未传；发布仍必填 |

## 前端动作

- 管理端仍应尽快补齐可编辑 `classifyName` 表单字段；本兼容仅保证旧客户端可继续保存年票等商品。
- 小程序侧契约不变，继续读取非空 `classifyName`。

## 发布与验证

- 需发布：`admin-config`、`order`（若生产票务写路径走 order 同步）
- 本地：`mvn -pl hellokitty-park-admin-config-service,hellokitty-park-order-service -am -DskipTests compile`
