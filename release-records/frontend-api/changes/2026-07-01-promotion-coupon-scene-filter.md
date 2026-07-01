# 促销优惠券场景过滤收紧

商城结算优惠券选择弹窗出现“餐饮抵扣券”，原因是促销服务查询可用券时把会员券资产 `scene_type=ALL` 单独作为放行条件，导致餐饮模板在资产场景为 `ALL` 时也能进入 `MALL` 场景。

## 本次修正

| 模块 | 变更 |
| --- | --- |
| promotion | `selectAvailableCoupons` 同时校验券模板场景和会员券资产场景，任何一侧不是当前场景或 `ALL` 都不返回 |
| promotion | `selectMissingCrmCouponsForUser` 回填 CRM 券实例时同样校验模板场景，避免跨场景资产被补入当前场景 |
| promotion | `selectMemberCoupons` 按 `sceneType` 查询会员券时同步使用模板场景和资产场景双重过滤 |

## 影响接口

- `POST /api/bff/orders/confirm`
- `GET /api/bff/promotion/coupons/available`
- `GET /api/bff/member/coupons?sceneType=...`

## 前端影响

- 商城 `sceneType=MALL` 确认单和可用券弹窗不会再展示仅适用于餐饮的券。
- 普通“我的优惠券”列表不传 `sceneType` 时不受影响，仍按当前会员券资产列表展示。

## 发布验证

- 发布 `promotion` 后，用商城订单确认页打开“选择优惠券”，确认餐饮券不再出现在可选列表。
- 对照餐饮订单确认页，确认餐饮券仍能在 `DINING` 场景正常返回。
