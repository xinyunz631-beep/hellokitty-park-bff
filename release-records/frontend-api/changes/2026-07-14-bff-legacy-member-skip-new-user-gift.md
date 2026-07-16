# 迁移老会员排除新人礼

## 原因

- 迁移会员档案使用 `LEGACY_` 会员号，手机号首次授权只是在小程序身份和既有老会员之间建立绑定。
- BFF 曾把“手机号首次绑定或档案切换”统一判定为新注册，导致迁移老会员错误触发新人礼。

## 调整

| 端 | 方法 | 路径 | 行为 |
| --- | --- | --- | --- |
| 小程序 | POST | `/api/bff/auth/mini-program/phone/authorize` | 自动绑定到 `LEGACY_` 档案时返回 `registeredNow=false`、`newUserGift=null`，不调用新人礼触发接口 |
| 小程序 | GET | `/api/bff/auth/mini-program/new-user-gift` | 当前会员为 `LEGACY_` 档案时直接返回空，不展示历史误发新人礼 |

普通新会员首次注册及新人礼触发逻辑保持不变，前端路径、入参和响应结构不变。

## 发布

- 已发布模块：`hellokitty-park-bff-service`。
- 生产已用 3 个迁移老会员完成手机授权，均保持 `LEGACY_` 档案且新人礼记录为 0，符合老会员不发券规则。
- 2026-07-14 21:41 复核：普通新会员新人礼记录 2 条、2 条均 `success`，共生成 10 张券；`crm_member_coupon_instance=10`、`promotion_member_coupon=10`，其中 `LEGACY_` 记录为 0。
- 活动运行态为 `published/running`，每个新会员配置 5 张券，有效期至 2099-07-31。
