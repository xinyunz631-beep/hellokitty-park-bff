# 管理端票务发布阻断智游宝商品编码缺失

## 背景

- 管理端 SKU 已支持保存 `zhiyoubaoGoodsCode`，订单创建也会在缺编码时返回 `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`。
- 但后端 `PATCH /api/admin-config/ticket/products/{id}/status` 之前可绕过前端直接把缺编码商品改成 `pendingReview/published`，导致问题延后到小程序下单。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `PATCH /api/admin-config/ticket/products/{id}/status` | 当目标状态为 `pendingReview` 或 `published` 时，后端校验 `skuRules[].zhiyoubaoGoodsCode`；任一 SKU 缺失则返回业务错误 |

## 错误码

| code | message |
| --- | --- |
| `ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING` | `票务商品发布前必须配置智游宝商品编码：<SKU 名称>` |

## 规则

- `draft/offline/archived` 不做智游宝编码阻断。
- 该校验只阻断状态流转，不影响草稿保存和商品正文编辑。
- 完整审核流、审核态字段和驳回原因仍是后续独立实现包。

## 发布/验证

- 本地 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- 已提交并推送 `42af50d fix(admin-config): 阻断缺智游宝编码发布` 到 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config` 到 UAT；该 fallback 执行 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web 构建号。
- UAT `hellokitty-admin-config` supervisor 状态 `RUNNING`，本机健康检查 `http://127.0.0.1:8086/actuator/health` 返回 `{"status":"UP"}`。
- UAT OpenAPI `/v3/api-docs` 已包含 `PATCH /api/admin-config/ticket/products/{id}/status`。
- UAT 外网受保护路由 `PATCH https://hellokitty-uat.yoursite.xin/api/admin-config/ticket/products/TICKET_TEST/status` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`a5788602e40c443484a3a7811ce5d876`，管理端鉴权边界未放开。
