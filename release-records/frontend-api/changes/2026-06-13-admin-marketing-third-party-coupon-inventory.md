# 管理后台三方券模板和导入批次接口

## 基本信息

- 日期：2026-06-13
- 影响端：后端管理平台、hkp-admin
- 来源模块：`hellokitty-park-admin-config-service`
- 变更类型：新增接口/存储落库/导出文件/三方边界说明

## 涉及接口

| 方法 | Path | 说明 |
| --- | --- | --- |
| GET | `/api/admin-config/marketing/third-party-coupons` | 分页查询三方券模板和库存汇总 |
| POST | `/api/admin-config/marketing/third-party-coupons` | 新增三方券模板 |
| GET | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}` | 查询三方券模板详情 |
| PUT | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}` | 编辑三方券模板 |
| PATCH | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/operation` | 操作模板状态 |
| GET | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` | 分页查询模板下导入批次 |
| POST | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` | 创建导入批次并落三方券码库存 |
| PATCH | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/operation` | 操作批次状态，`void` 会作废可用库存码 |
| GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/upload-records` | 查询批次上传记录和失败快照 |
| POST | `/api/admin-config/marketing/third-party-coupon-uploads/{uploadRecordId}/failures/export` | 生成失败明细 CSV 导出任务 |
| GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/statistics` | 查询批次码库存统计 |
| GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes` | 分页查询批次码库存 |
| POST | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes/export` | 生成码清单 CSV 导出任务 |

## 前端影响

- 管理端可新增三方券库存页面，菜单权限为 `MARKETING_THIRD_PARTY_COUPON`。
- 所有接口走后台控制台鉴权：`Authorization: Bearer <accessToken>`；不使用小程序 BFF token，也不需要小程序签名。
- 批次创建请求必须提供真实券码数组：`codes`、`codeRows`、`rows` 或 `items`。后端不会自动生成或 mock 三方券码。
- 导入结果返回 `totalCount/successCount/failCount/uploadStatus`；空券码和重复券码进入上传记录 `failureRows`，可调用失败导出接口获取 CSV。
- 码清单导出返回 `exportId/downloadUrl/filePath/status=finished`；单次最多导出 50000 条。

## 边界说明

- 本能力只管理后台三方兑换券库存，落库到 `admin_third_party_coupon_*`。
- 不写 `crm_member_coupon_instance`，不创建 CRM 发券任务，不触发 BFF worker。
- 不调用智游宝或深大票务 API；供应商编码只作为后台库存归类字段。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -Dtest=ThirdPartyCouponAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-admin-config-service -am test`
- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 本地已通过：`git diff --check`
- UAT 发布：提交 `0a33cfe` 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`、`promotion`、`bff`；`admin-config` health 为 `UP`。
- UAT OpenAPI：运行时已包含全部三方券库存路径：`/api/admin-config/marketing/third-party-coupons`、`/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}`、`/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/operation`、`/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches`、`/api/admin-config/marketing/third-party-coupon-batches/{batchId}/operation`、`/api/admin-config/marketing/third-party-coupon-batches/{batchId}/upload-records`、`/api/admin-config/marketing/third-party-coupon-uploads/{uploadRecordId}/failures/export`、`/api/admin-config/marketing/third-party-coupon-batches/{batchId}/statistics`、`/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes`、`/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes/export`。
- UAT 鉴权：匿名 `GET /api/admin-config/marketing/third-party-coupons?page=1&pageSize=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
