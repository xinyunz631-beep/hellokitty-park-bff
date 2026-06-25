# 2026-06-14 P0 优惠券/票务/K 币后端接口变更

## 分支与提交

- 分支：`uat`
- 目标模块：`admin-config`、`member`、`order`、`bff`
- 前端基线：`hkp-admin@55c40ab`

## 已完成

### 通用分页

- `PageResult` 新增 `page/current/pageSize`，保留旧构造兼容。
- 三方券库存首屏 `GET /api/admin-config/marketing/third-party-coupons?page=1&pageSize=1` 在空表或迁移未完成读异常时返回真实空分页：`total=0,list=[],page/current/pageSize`，不再 500。

### 定向发券失败行

- 新增 `GET /api/admin-config/marketing/issue-tasks/{taskId}/failures`
  - 返回 `recipientStatus/couponNos/packageNos/failureReason/retryCount/chunkNo/updatedAt`。
- 新增 `POST /api/admin-config/marketing/issue-tasks/{taskId}/failures/export`
  - 创建失败行导出任务记录，并写 CRM 发券任务操作流水。
- 新增 `POST /api/admin-config/marketing/issue-tasks/{taskId}/failures/retry`
  - 复用现有发券任务 `retry` 执行链，并标记 `retryFailedOnly=true`。

### 小程序 K 币

- 新增 `GET /api/bff/member/kcoin/balance`
  - BFF 从 JWT 推导当前用户，member-service 读取 `crm_member_profile.points_balance`。
- 新增 `GET /api/bff/member/kcoin/ledgers?page=&pageSize=&bizType=`
  - 读取 `admin_member_growth_record`，返回 `ledgerNo/bizType/pointsDelta/beforeBalance/afterBalance/relatedNo/createdAt`。
- 新增 `POST /api/bff/member/kcoin/exchanges`
  - 入参：`itemNo/quantity/channel/scene/idempotencyKey`。
  - 服务端校验 `crm_entry_config_item.points_cost/stock_available/extra_payload.couponTemplateId`。
  - 同一事务完成：扣 `crm_member_profile.points_balance`、扣 `crm_entry_config_item.stock_available`、写 `admin_member_growth_record`、写 `crm_member_coupon_instance`。
  - 返回：`exchangeNo/couponNos/packageNos/pointsCost/beforeBalance/afterBalance/pointsBalance`。
  - 错误码：`POINTS_BALANCE_NOT_ENOUGH`、`COUPON_STOCK_NOT_ENOUGH`、`COUPON_EXCHANGE_CODE_INVALID`、`COUPON_EXCHANGE_REPEATED`。
  - `idempotencyKey` 重复提交不会重复扣减。

### 票务

- `GET /api/bff/tickets/products` 新增 `categorySection` 透传，支持 `categorySection=fastPass`。
- 小程序票务日历 `availableStock` 改为扣除 `safetyStock`，与下单库存保护一致。
- `POST /api/bff/orders sceneType=TICKET` 智游宝出票失败后仍释放库存/优惠锁并关单，同时返回稳定错误码 `ORDER_ZHIYOUBAO_ISSUE_FAILED`，不再把关闭订单当成功返回。
- `POST /api/bff/orders/{orderNo}/pay` 对门票订单增加状态保护，非已出票状态不再误调 pay-service。

### 数据库

- 新增迁移 `V39__extend_crm_coupon_instance_returned_status.sql`。
- `crm_member_coupon_instance.coupon_status` 扩展支持 `RETURNED`，用于退款返还状态闭环。

## 仍需后续继续收口

- 小程序 `/api/bff/member/coupons`、`/api/bff/promotion/coupons/available|lock|confirm|release|refund-return` 当前仍以 promotion 事实源为主；CRM 券实例与订单优惠全量同源切换需要下一轮表级迁移和状态机改造。
- 三方券码库存分配到 CRM 券实例的全入口绑定还未全量接管；本次先补发券失败行、K 币兑换发券和三方券库存列表稳定性。

### 2026-06-17 收口状态

- CRM 发券/K 币兑换到小程序 promotion 查询面的同源同步已在 `2026-06-17-bff-coupon-kcoin-same-source.md` 补齐。
- 三方券码库存全入口绑定仍不在本次范围。

## 本地验证

```bash
JAVA_HOME=/Users/zhangxinyun/Library/Java/JavaVirtualMachines/openjdk-23.0.1/Contents/Home \
PATH="$JAVA_HOME/bin:$PATH" \
~/.local/bin/mvn -q -DskipTests \
  -pl hellokitty-park-common,hellokitty-park-admin-config-service,hellokitty-park-order-service,hellokitty-park-member-service,hellokitty-park-bff-service \
  -am compile
```

结果：通过。
