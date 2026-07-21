# 年卡订单赠送人可见与角色后缀

日期：2026-07-21

## 背景

- 年卡作为礼物购买时，订单只有购买人可见；被赠送人（持卡人）在自己的小程序订单里看不到，无法查看年卡状态和订单信息。
- 业务要求：购买人与被赠送人（按持卡人手机号或身份证匹配的会员）都能看到年卡订单，商品名按查看者角色区分后缀。

## 变更内容

- 订单可见性：order-service `ScopedOrderVisibilityPredicate` 新增年卡赠送分支——TICKET 订单存在 `member_annual_card` 且 `holder_mobile` 等于当前会员手机号、或 `holder_id_card` 等于当前会员档案身份证时，订单对当前会员可见。该谓词被订单列表、详情、聚合计数共用，三处同时生效；新增 `V112` 迁移为 `holder_id_card` 建索引。
- 角色后缀：年卡商品名按查看者角色拼后缀——下单手机号与持卡人手机号一致显示 `xxx年卡（自用）`，仅购买侧匹配显示 `xxx年卡（购买人）`，仅持卡人匹配显示 `xxx年卡（赠送人）`；`annualCards[]` 视图同步返回 `viewerRole`（SELF/BUYER/GIFTEE）与 `viewerRoleText`（自用/购买人/赠送人），供前端按需渲染。角色判定以手机号为准：身份证匹配只让被赠送人可见并显示（赠送人），不升级为（自用）；购买人只按下单账号/会员号/会员手机号判定，联系人手机号在赠送场景填的是被赠送人，不作为购买人依据（2026-07-21 生产单 TKT20260721170457186852228 回归修正）。
- 参数透传：order-service `/api/order/orders`、`/orders/{orderNo}`、`/orders/aggregate-counts` 新增可选 `idCard` 参数；BFF 会员 scope 增加 `idCardNo`（取 `CrmMemberProfileView.idCardNo`），订单列表/分页/详情/聚合计数/售后记录链路同步透传；评价链路仅服务商城订单，身份证匹配不参与。
- 待支付订单赠送人不可见（支付成功履约才生成年卡资产）；非 scope 路径（非会员）行为不变；`/orders/status-counts` 角标仍只统计本人订单。

## 前端影响

- 小程序/hkp-mp 零改动：`items[].itemName` 直接带角色后缀；`annualCards[]` 新增两个只读字段可选使用。
- 赠送人可见完整订单（含金额）；年卡本就不支持在线退款，无操作权限差异。

## 验证

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-order-service,hellokitty-park-bff-service,hellokitty-park-admin-config-service -am compile` 通过。
- `UnifiedOrderServiceTest` 81/81 通过（新增赠送人手机号匹配、同人自用、购买人、身份证匹配 4 个用例）；`OrderLifecycleMapperXmlTest` 5/5 通过。
- `hellokitty-park-bff-service` 全量 96/96 通过（scope/Feign 透传与售后/评价链路回归）。
- `xmllint --noout OrderLifecycleMapper.xml`、`git diff --check` 通过。
