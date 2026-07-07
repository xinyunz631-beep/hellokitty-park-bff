# 小程序会员单张券详情 BFF

- 日期：2026-07-07
- 契约来源：`hkp-admin@feature/admin-business-platform` 最新提交 `83da9c9d186e332e6dc0d20901c2ef2c94869fe5`
- 前端契约文件：`docs/codex/admin-api-requirements/mp-bff-requirements/coupon-detail-bff-required-interface-2026-07-07.md`

## 变更摘要

新增小程序单张券详情接口：

| 方法 | Path | 鉴权 | 签名 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/member/coupons/{couponNo}` | 登录 | 不需要 HMAC | `PromotionCouponAssetView` |

小程序券详情页后续可直接按 `couponNo` 查询当前登录会员拥有的券，不需要再分别请求 `AVAILABLE/USED/EXPIRED` 三类列表后在前端聚合匹配。

## 后端实现落点

| 层级 | 代码路径 |
| --- | --- |
| BFF Controller | `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/controller/member/BffMemberCouponController.java#coupon` |
| BFF Feign Client | `hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/client/PromotionClient.java#memberCoupon` |
| Promotion Controller | `hellokitty-park-promotion-service/src/main/java/com/example/hellokitty/promotion/controller/PromotionController.java#memberCoupon` |
| Promotion Service | `hellokitty-park-promotion-service/src/main/java/com/example/hellokitty/promotion/service/PromotionService.java#memberCoupon` |
| Repository | `PromotionDataRepository.findMemberCoupon(String userId, String couponNo, OffsetDateTime bizTime)` |
| MyBatis Mapper | `PromotionMemberCouponMapper.selectMemberCoupon(userId, couponNo, bizTime)` |

## 行为说明

- BFF 从当前 `Authorization: Bearer <accessToken>` 登录态派生 `externalUserId/userId`。
- 前端禁止传入 `memberNo/openId/phone/externalUserId/userId`。
- GET 登录接口不需要 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature`。
- promotion 查询前执行与列表接口一致的历史 CRM 券懒同步。
- 查询条件固定为 `userId + couponNo`，不会返回其它会员券号。
- 响应字段与列表券项 `PromotionCouponAssetView` 保持一致，覆盖 `AVAILABLE/LOCKED/USED/EXPIRED/VOIDED/RETURNED/FROZEN/DISABLED` 等状态。
- 其它会员券号或不存在返回 `BFF_MEMBER_COUPON_NOT_FOUND`。
- 会员退出态返回 `BFF_MEMBER_LOGGED_OUT`，不让前端误判为券不存在。

## 前端影响

- `pkg-member/pages/coupon-detail/index` 可把 `fetchCouponDetailData(couponNo)` 切换为 `GET /api/bff/member/coupons/{couponNo}`。
- 切换后可删除详情页内部“三状态列表聚合匹配”的兜底逻辑。
- 我的券列表 `GET /api/bff/member/coupons` 继续只服务列表页，不承担详情页事实源。

## 验证

- 已先补失败测试再实现。
- 本地新增行为窄测试通过：

```bash
~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-promotion-service -am -Dtest='BffMemberCouponControllerTest#couponDetailShould*,PromotionServiceTest#memberCouponShould*,PromotionControllerTest#memberCouponShould*' -Dsurefire.failIfNoSpecifiedTests=false test
```

- 同一模块全量 `PromotionServiceTest` 仍有既有 ID 前缀断言失败：`BusinessNoGenerator.nextTimeRandomNo("QUOTE"/"PROMO")` 当前返回数字型业务号，旧断言仍期待 `QUOTE/PROMO/CP` 前缀；本次未改 ID 生成逻辑。

## 发布

- 待发布模块：`hellokitty-park-bff-service`、`hellokitty-park-promotion-service`
- Jenkins/部署：本窗口不触发，由用户手动发布。
