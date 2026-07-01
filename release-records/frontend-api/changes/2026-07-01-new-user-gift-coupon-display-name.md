# 新人礼券名展示字段修正

## 背景

生产新人注册礼弹窗和“我的优惠券”截图中出现 `新人礼-小礼物`，排查确认这是运营礼品名 `giftObjectName`，不应作为小程序券名展示。生产记录 `15618789180` 对应的 5 张券号均指向同一个券模板 `1882234`，属于活动配置层问题；本次代码修正字段映射，避免后端继续把礼品名写入 `couponName`。

## 本次修复

- `promotion` 新人礼运行态 `giftItems[]` 返回时，`couponName/displayName/templateName` 优先取真实券模板标题或模板编码，不再优先使用 `giftObjectName`。
- `admin-config` 同步相同映射口径，保证管理端重试/内部运行态读取一致。
- 已存在触发记录再次查询时也按活动配置和 `couponNos[]` 重新装饰 `giftItems[]`，不再复用历史 payload 里错误的 `couponName`。
- 当 `amountText` 和 `giftObjectName/couponName` 完全相同时，后端按券模板重新生成金额展示，避免继续显示 `新人礼-小礼物`。
- 对 `couponType=GIFT` 或 0 元模板，`amountText` 统一返回 `专享`，避免小程序弹窗展示 `¥0/￥0`。

## 前端影响

| 方法 | 路径 | 影响 |
| --- | --- | --- |
| GET/POST | `/api/bff/member/new-user-gift`、`/api/bff/auth/mini-program/phone/authorize`、`/api/bff/auth/member/status` | `newUserGift.giftItems[].couponName/displayName/templateName` 不再返回运营礼品名；小程序可继续按 `couponName/displayName/templateName/amountText` 展示。 |
| GET | `/api/bff/member/coupons` | 会员券列表仍按实际发出的 `templateNo` 返回券模板名；如果新人礼配置里 5 项都是同一个 `giftObjectId`，列表会真实显示同一模板的多张券实例。 |

## 验证

- 生产只读核对：手机号 `15618789180` 最近一次新人礼记录触发于 `2026-07-01 16:29`，5 个 `couponNos[]` 均对应 `template_no=1882234`，说明当前活动配置实际发了同一券模板 5 张。
- 生产只读复核：`2026-07-01 17:07` 最新触发记录仍为 5 个 `giftItems[].giftObjectId=1882234`，会员券实例也都是 `template_no=1882234 / 注册新人礼 / GIFT / 0元`；代码只能修展示，真实发券必须改活动配置。
- 本地 `promotion,admin-config -am -DskipTests -Dcode.quality.skip=true compile` 通过。
- 小程序 `npm run -s typecheck`、`npm run -s check:package-boundary` 通过。

## 发布建议

- 需要发布 `promotion` 和 `admin-config`。
- 需要上传小程序包，弹窗前端已同步隐藏 `新人礼-小礼物` 并把弹窗说明里的张数按实际 `giftItems.length` 展示。
- 仍需在管理端把当前新人礼活动的 5 个 `giftObjectId/couponTemplateId` 改为 5 个目标券模板；否则后端会继续真实发同一模板的 5 张券实例。
