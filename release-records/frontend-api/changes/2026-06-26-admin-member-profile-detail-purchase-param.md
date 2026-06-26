# 管理端会员详情消费统计参数绑定修复

日期：2026-06-26

影响端：后端管理平台、hkp-admin

## 背景

会员档案列表新增消费时间和购买行为筛选后，列表查询正常，但会员详情 `GET /api/admin-config/members/profiles/{memberNo}` 复用同一会员档案 SQL 片段时没有传入 `purchaseStartAt/purchaseEndAt` 参数，MyBatis 动态 SQL 在详情、lookup、手机号查重、卡号反查等入口会触发参数绑定异常，前端表现为接口 failed。

## 后端变更

- `findProfileRowByMemberNo` 和 `findProfileRowForLookup` mapper 方法补齐 `purchaseStartAt/purchaseEndAt` 参数。
- 详情、会员 lookup、手机号查重、卡号反查、会员补录查重等不需要消费时间窗口的调用统一传 `null`。
- HTTP 路径、请求参数和响应字段不变。

## 前端影响

- 前端不用改调用路径或字段。
- 发布 `admin-config` 后，会员详情接口不再因为消费统计 SQL 参数缺失返回 500。
- 复验问题会员：`MBR_A1330DA3B4AD4BF5`。

## 鉴权

- 仍走管理端控制台登录态：`Authorization: Bearer <accessToken>`。

## 错误码

- 不新增业务错误码。

## 验证

- 本地 `admin-config -am compile` 通过。
- 本轮不新增 Flyway/SQL。

## 待发布

- 需要发布 `admin-config`。
