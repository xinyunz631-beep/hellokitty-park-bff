# 免费领券活动领取模式和发布校验补强

## 背景

`hkp-admin@7549f36` 更新免费领券活动中心契约：小程序需要活动级一键领取和子项级单券直领，管理端发布后不能仍停留草稿，发布检查要提前阻断不可领取的券模板，避免小程序领取时才返回“优惠券当前不可领取”。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| 小程序 BFF | `/api/bff/activity-center/free-claim-activities` 和详情响应补 `canClaimAll/claimableGiftCount/totalCouponCount`，并给 `giftItems[]` 补 `giftId/templateNo/couponTemplateId/displayName/claimUnitCount/claimedByCurrentMember/remainingStock/canClaim/cannotClaimReason` |
| 小程序 BFF | `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 支持 `claimMode=activityAll/singleGift`；不传 `claimMode` 时按 `giftId` 兼容推导 |
| 小程序 BFF | P0 每个 gift 固定发 1 张券，`sendNumber` 和 `quantity>1` 不再导致一次点击多发券；单券直领只处理指定 `giftId` |
| 小程序 BFF | 领取响应新增 `claimMode/claimedGiftId/claimedGiftItems[]/failedGiftItems[]/issuedCount/canClaimAll`，部分失败不再丢失 gift 级失败原因 |
| 管理端 | `PATCH /api/admin-config/activity-center/free-claim-activities/{activityId}/operation` 的 `publish/resume` 强制 `publishStatus=published`，并按时间窗返回 `activityStatus=scheduled/running/ended` |
| 管理端 | `POST /api/admin-config/activity-center/free-claim-activities/{activityId}/publish-check` 增加券模板存在性、启用/上架、库存和可领取时间窗检查 |

## 前端影响

- 管理端发布按钮仍调用原路径；发布后以前端响应里的最终 `publishStatus/activityStatus` 为准刷新行状态。
- 管理端发布前应展示 `publish-check.blockers[]`，其中可能新增“优惠券模板未启用或未上架”“库存不足”“不在可领取时间窗”等业务阻断。
- 小程序活动列表和详情可直接读取 `canClaimAll/claimableGiftCount/totalCouponCount` 和 gift 级 `canClaim/cannotClaimReason`。
- 小程序领取活动全部礼品时传 `{ claimMode: "activityAll", idempotentKey }`；单券直领传 `{ claimMode: "singleGift", giftId, idempotentKey }`。
- `quantity` 当前只兼容接收，P0 固定按每个 gift 1 张发放；前端不要用 `sendNumber` 当作一次点击发券数量。
- 当前会员身份仍只由 BFF 登录态注入；前端传 `memberNo/openId/externalUserId/phone/userId` 会被忽略。

## 验证

- `~/.local/bin/mvn -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- 定向测试执行被仓库已有 testCompile 问题阻断：`BffMiniProgramAdControllerTest/BffTicketControllerTest` 仍引用已迁移的 `AdminConfigClient`，`CouponVerificationServiceTest/InternalMiniProgramTicketControllerTest` 等仍引用已删除类型。

## 待发布模块

- `admin-config`
- `bff`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
