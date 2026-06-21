# K 币兑换运行时口径重新收紧到 EXCHANGE 域

日期：2026-06-22

## 背景

- frontend API 记录和 `hkp-admin` 最新券链路复核都要求：`POST /api/bff/member/kcoin/exchanges` 只能消费 `GET /api/bff/crm/entries/exchanges` 暴露出来的兑换商品。
- 当前 `member-service` 运行时代码仍把 `crm_entry_config_item.item_type IN ('EXCHANGE','COUPON')` 都当成可兑换商品，和既有 API 记录不一致。

## 本次修复

| 接口 | 修复前 | 修复后 |
| --- | --- | --- |
| `POST /api/bff/member/kcoin/exchanges` | 兑换时会接受 `itemType=EXCHANGE` 或 `itemType=COUPON` 的 CRM 入口商品 | 只接受 `itemType=EXCHANGE` 的兑换商品；`COUPON` 域入口提交会按“兑换商品不存在或未启用”拒绝 |

## 后端落点

- `hellokitty-park-member-service/src/main/java/com/example/hellokitty/member/repository/CrmMemberRepository.java`
- `hellokitty-park-member-service/src/test/java/com/example/hellokitty/member/repository/CrmMemberRepositoryTest.java`

## 前端影响

- K 币兑换入口继续只使用 `/api/bff/crm/entries/exchanges` 返回的商品。
- 领券中心或券类入口即使配置了 `pointsCost`，也不能再被当成兑换商品直接提交到 `/api/bff/member/kcoin/exchanges`。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-member-service,hellokitty-park-common -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-member-service,hellokitty-park-common -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=CrmMemberRepositoryTest test`
