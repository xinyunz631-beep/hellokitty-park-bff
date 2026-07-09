# 管理端小程序兑换码改为生产六码规则

## 基本信息

- 日期：2026-07-05
- 分支：uat -> prod
- 后端提交：`41d5d38`
- 生产合并：`f7b4042`
- 前端提交：`hkp-admin@39aa374`
- 发布环境：生产已发布
- 影响端：后端管理平台、hkp-admin、小程序
- 变更类型：行为变更/展示调整

## 变更摘要

管理端生成小程序兑换码时，系统自有码固定生成 6 位兑换码，格式为 4 位大写字母 + 2 位数字，例如 `ABCD12`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupon-codes/generate` | 新生成自有码使用旧短码策略，且管理端生成弹窗仍展示“兑换码前缀” | `exchangeCode` 固定为 `[A-Z]{4}\d{2}`；`couponNo` 继续为内部 16 位数字券号；请求无需传 `codePrefix` | hkp-admin 生成弹窗移除“兑换码前缀”，展示 6 位规则说明 |
| POST | `/api/bff/promotion/coupons/exchange` | 小程序按 `exchangeCode` 兑换，大小写和分隔符由后端归一化 | 入参不变；新生成码可直接用 6 位兑换码兑换 | 小程序无需改接口 |

## 请求变化

- 新增字段：无
- 删除字段：无；`codePrefix` 不再由 hkp-admin 生成入口提交
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无
- 数据行为：新生成自有码的 `exchangeCode/exchangeCodeDisplay` 为 6 位 `4 大写字母 + 2 数字`；`couponNo` 仍用于内部查询和排障

## 前端改造

- 是否需要改造：需要，hkp-admin 已改
- 改造点：生成小程序兑换码弹窗移除“兑换码前缀”，预览和提示统一显示 `ABCD12` 样例与六码规则
- 兼容策略：三方导入码包入口的“券码前缀”保留，服务端继续兜底忽略生成接口残留的 `codePrefix`

## 验证记录

- 本地后端：`admin-config -am compile/package` 通过；生成逻辑断言 `exchangeCode` 为 `[A-Z]{4}\d{2}`、`couponNo` 为 16 位内部券号。
- 本地前端：hkp-admin `typecheck/build` 通过。
- 后端生产发布：`hellokitty-park-admin-config-service` 已发布生产双机，构建号 `hkp-coupon-code-20260705-41d5d38`；`172.17.0.15`、`172.17.0.7` 健康检查均为 `UP`。
- 前端生产发布：GitHub Actions run `28714737776` 发布成功；当前静态 release 为 `/opt/hellokitty-park/static/hkp-admin/releases/38-39aa374ae6c7`。
- 生产烟测：`GET /api/admin-config/status` 返回 `200` 且 `status=UP`；匿名访问 `/api/admin-config/marketing/coupon-codes?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，鉴权边界正常；`/admin/` 返回 `200`；生产静态包命中 `ABCD12` 生成示例。
- 备注：定向 JUnit 被仓库既有 `admin-config` 测试编译缺类阻断；发布模块 `admin-config`、`hkp-admin`。
