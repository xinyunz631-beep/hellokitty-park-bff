# BFF 会员身份脱敏和 token 派生

## 背景

小程序会员、券、订单和支付链路统一收紧当前用户身份处理：前端只携带 BFF token，不能提交或依赖 `userId`、`openId`、`externalUserId`、`memberNo`、`channelOpenId`、`payerId` 等会员或渠道身份字段。

## 变更范围

| 接口 | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- |
| `/api/bff/crm/**` | 部分响应包含 `memberNo/externalUserId` 等内部身份字段 | BFF 响应 DTO 脱敏，不返回 openId/userId/memberNo | 不再读取这些字段，页面展示使用昵称、手机号、等级、地址等展示字段 |
| `GET /api/bff/promotion/coupons/available` | query 需要 `userId` | query 只需要 `sceneType` 和可选 `orderAmountCent`，BFF 用 token 派生当前用户 | 删除前端 `userId` 入参 |
| `POST /api/bff/promotion/quote` | 请求体可携带 `userId` | BFF 覆盖/注入当前 token 用户；前端传入 `userId` 无效 | 不再提交 `userId` |
| `POST /api/bff/promotion/lock|confirm|release` | 只按快照号/订单号操作 | promotion-service 校验快照归属当前 token 用户 | 请求体不新增字段，继续传快照号、订单号、支付号或原因 |
| `GET /api/bff/orders`、`GET /api/bff/orders/{orderNo}` | 响应 `OrderView.userId` | 响应 `BffOrderView`，不返回 `userId` | 不再读取订单 `userId` |
| `POST /api/bff/pay/prepay` | 前端可传 `userUuid/channelOpenId/payerId` | BFF 根据 token 内部注入渠道用户标识 | 删除这些字段 |
| `GET /api/bff/pay/payments/{payNo}` | 只按 `payNo` 查询 | pay-service 校验支付流水归属当前 token 用户 | 调用方式不变 |
| accessToken | JWT payload 包含 `ext/plat/appId` | JWT payload 只包含安全的 `iss/sub/jti/iat/exp`，真实身份存服务端登录态 | 不要解析 token 获取业务身份；旧 accessToken 发布后需 refresh 或重新登录 |

## 鉴权和签名

- 登录和刷新接口仍公开。
- 除登录/刷新外，所有小程序 BFF 业务接口继续要求 `Authorization: Bearer <accessToken>`。
- 写接口继续要求 BFF 签名头。
- 旧 accessToken 在本次发布后可能因没有服务端 access session 返回 `401 AUTH_TOKEN_SESSION_EXPIRED`；前端应走 refresh，refresh 失败再重新登录。

## 验证

- 本地执行 `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-promotion-service,hellokitty-park-pay-service -am test` 通过。
- 新增 JWT 回归测试确认 accessToken payload 不包含 `ext/plat/appId/externalUserId/openId/memberNo`。
- 新增 promotion 快照归属测试确认不同用户不能锁定他人的试算快照。
- UAT 待发布后验证：匿名 `/api/member/status` 返回 `404 BFF_ROUTE_NOT_FOUND`；新 accessToken payload 无身份字段；匿名 BFF 业务接口仍返回 `401 AUTH_TOKEN_MISSING`。
