# K 币兑换商品类型收紧为 EXCHANGE 域

## 背景

- `hkp-mp@7f108ad` 已把领券中心里的 K 币兑换入口从 `/api/bff/crm/entries/coupons` 收紧到 `/api/bff/crm/entries/exchanges`。
- 但 member-service 运行态 `CrmMemberRepository.lockKcoinItem(...)` 之前仍允许 `item_type IN ('EXCHANGE', 'COUPON')`，会继续默许券入口和兑换入口混域。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/member/kcoin/exchanges` | 兑换时会接受 `itemType=EXCHANGE` 或 `itemType=COUPON` 的 CRM 入口商品 | 只接受 `itemType=EXCHANGE` 的兑换商品；`COUPON` 域入口提交会按“兑换商品不存在或未启用”拒绝 | 前端 K 币兑换入口只继续使用 `/api/bff/crm/entries/exchanges` 返回的商品，不再把领券中心券入口混用成兑换商品 |

## 后端实现

- `hellokitty-park-member-service`
  - `CrmMemberRepository.lockKcoinItem(...)`
    - 查询条件从 `item_type IN ('EXCHANGE', 'COUPON')` 收紧到 `item_type = 'EXCHANGE'`
- 没有新增路径、字段或错误码。
- 现有失败语义保持不变：提交错域商品仍返回 `COUPON_EXCHANGE_CODE_INVALID`

## 前端影响

- `POST /api/bff/member/kcoin/exchanges` 现在和 `GET /api/bff/crm/entries/exchanges` 口径严格一致。
- 领券中心的券类入口即使配置了 `pointsCost`，也不能再被当成 K 币兑换商品直接提交。
- 运营不需要再同时维护 “同一商品既放 COUPON 又放 EXCHANGE 才能兑换” 这种双域口径。

## 验证

- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-member-service -am compile`
- `git diff --check`
- 运行时代码提交：`212a323 fix(member): 收紧K币兑换商品类型`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `member`
- UAT 验证：
  - member health：`http://47.99.149.184:8083/actuator/health` -> `200 UP`
  - 匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/member/kcoin/exchanges` -> `401 AUTH_TOKEN_MISSING`
  - 带登录态真实 `EXCHANGE`/`COUPON` 商品对比样本仍待联调复验
