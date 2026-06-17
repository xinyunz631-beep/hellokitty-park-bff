# 管理端票务商品 categorySection 查询参数

## 背景

- `hkp-admin` 文档和票务页面要求 `GET /api/admin-config/ticket/products` 支持 `categorySection` 查询参数，用于按票务商品分区筛选快速通等商品。
- 后端 service/repository/mapper 已具备 `categorySection` 过滤能力，但 controller 未暴露 query 参数。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/ticket/products` | 新增 query `categorySection?`，与既有 `keyword/publishStatus/productType/channel/page/current/size/pageSize` 一起使用 |

## 规则

- `categorySection` 原样透传到已有票务商品查询逻辑；例如 `categorySection=fastPass` 可筛快速通分区。
- 不改变响应结构，不改变新增、编辑、状态变更和小程序票务 BFF。

## 发布/验证

- 本地 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- 已提交并推送 `5f96114 feat(ticket): 补齐票务商品分区查询` 到 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config` 到 UAT；运行包 `/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar` 更新时间为 `2026-06-18 01:08 CST`。
- UAT `hellokitty-admin-config` supervisor 状态 `RUNNING`，本机健康检查 `http://127.0.0.1:8086/actuator/health` 返回 `{"status":"UP"}`。
- UAT OpenAPI `/v3/api-docs` 中 `GET /api/admin-config/ticket/products` 已包含 query `categorySection`，且为 `required=false`。
- UAT 外网受保护路由 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/ticket/products?categorySection=fastPass` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，鉴权边界未放开。
