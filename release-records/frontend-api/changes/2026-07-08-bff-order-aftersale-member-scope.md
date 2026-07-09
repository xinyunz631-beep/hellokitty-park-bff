# 小程序售后列表按会员手机号归属查询

## 背景

生产 APPID 切换后，同一手机号会员会生成新的当前 APPID openId。历史退款订单仍可能保留旧 APPID openId，但订单中心已经按 `memberNo/memberPhone/contactPhone` 合并展示。

小程序 `GET /api/bff/orders/aftersales` 仍按当前 `externalUserId/openId` 拉取订单，再在 BFF 本地过滤退款/售后状态，导致旧 APPID openId 下的已退款订单在“我的订单-退款/售后”可见，但独立“售后列表”为空。

生产继续核对发现，部分旧退款订单没有 `context.memberNo/context.memberPhone`，只保留了订单联系人手机号 `contact_phone`。这些订单即使 BFF 已传当前会员手机号，order-service 会员范围查询仍可能漏掉。

## 变更

- BFF 售后列表改为先解析当前会员资料，取得 `memberNo` 和手机号。
- `GET /api/bff/orders/aftersales` 改为调用 order-service scoped 查询：
  - `sceneType=ALL`
  - `status=aftersale`
  - 传入 `memberNo/phone/includeNonMemberOrders`
- 售后进度页读取订单详情时，若当前 token 能解析出会员资料，也改用 scoped 详情查询，避免旧 APPID openId 的退款订单列表可见但进度页打不开。
- order-service 会员范围查询补充绑定手机号的 `contact_phone` 兜底：
  - 当前会员手机号与订单 `contact_phone` 一致时可归入当前会员订单范围。
  - 如果订单 `context.memberPhone` 存在且与当前手机号不同，仍不会跨手机号串单。

## 前端影响

- 路径、入参、响应字段不变。
- 前端无需新增参数。
- APPID 切换后，同手机号/会员号下旧 openId 的退款成功、退款中、售后订单会出现在售后列表。
- 售后进度页可打开这些旧 openId 退款订单。

## 发布验证

- 待发布模块：`hellokitty-park-bff-service`。
- 发布后用手机号 `13451896732` 登录小程序复验：
  - `GET /api/bff/orders/aftersales`
  - `GET /api/bff/orders/{orderNo}/aftersales/progress`
  - 售后列表应能看到同手机号下旧 APPID openId 的已退款订单，计数不再为 0。
- 生产只读预估：`13451896732` 当前会员作用域可见售后 17 条，其中旧 `contact_phone` 路径补入 18 条订单；`13415896732` 生产未查到会员档案和订单手机号记录。
- 本地验证：
  - `BffOrderAftersaleServiceTest` 覆盖售后列表 scoped 查询和旧 openId 订单进度页 scoped 详情查询。
  - `OrderLifecycleMapperXmlTest` 覆盖 order-service `contact_phone` 兜底片段。
