# 管理端小程序兑换码改为生产六码规则

## 基本信息

- 日期：2026-07-05
- 分支：uat -> prod
- 提交：本次提交
- 发布环境：生产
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

- 环境：本地
- 请求：POST `/api/admin-config/marketing/coupon-codes/generate`
- 结果：`admin-config -am compile/package` 通过；hkp-admin `typecheck/build` 通过；生成逻辑断言 `exchangeCode` 为 `[A-Z]{4}\d{2}`、`couponNo` 为 16 位内部券号
- 备注：定向 JUnit 被仓库既有 `admin-config` 测试编译缺类阻断；发布模块 `admin-config`、`hkp-admin`
