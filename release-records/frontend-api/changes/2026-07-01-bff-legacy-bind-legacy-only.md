# 老会员绑定按手机号命中会员档案

日期：2026-07-01

## 背景

`POST /api/bff/crm/legacy-bind` 绑定接口应由前端提交微信 `getPhoneNumber` 返回的动态 `code`，BFF 服务端换取手机号后，以手机号查询到的会员档案为绑定目标。此前实现只校验手机号非空并生成 `LEGACY_手机号`，后续又收紧为只允许 `LEGACY_IMPORT/LEGACY:*` 导入档案，都会导致前端提示和业务口径不一致。

## 变更

- `POST /api/bff/crm/legacy-bind` 对小程序只接收 `{ "code": "微信 getPhoneNumber 返回的动态 code" }`，不再接收前端直传手机号。
- BFF 使用 `code` 服务端换取手机号，再调用 member-service 按手机号查询 active 会员档案。
- 手机号查到会员档案即认为可作为绑定目标，不再限制 `appId=LEGACY_IMPORT` 或 `externalUserId=LEGACY:*`。
- 手机号未查到任何会员档案时，不创建当前会员档案、不写 `crm_legacy_member_bind`，返回：
  - `success=false`
  - `code=CRM_LEGACY_MEMBER_NOT_FOUND`
  - `message=未查询到会员信息`
- 手机号查到的会员档案就是当前登录会员时，不写 `crm_legacy_member_bind`，返回：
  - `success=false`
  - `code=CRM_LEGACY_BIND_CURRENT_MEMBER`
  - `message=手机号一致,无需绑定`
- 命中其它会员档案时复用手机号授权自动绑定口径：
  - 软删除当前微信/支付宝临时档案。
  - 将当前登录身份绑定到查询命中的会员档案。
  - 保留目标会员 `memberNo`、等级、积分、储值余额、消费汇总等已写在会员档案上的资产。
  - 补齐 `crm_legacy_member_bind` 和 `crm_member_stat` 兜底记录。
- `crm_legacy_member_bind.legacy_member_no` 使用目标会员原编号，不再写 `LEGACY_手机号`。
- 历史订单仍按老系统消费导入数据保留，不在本次绑定接口中逐单迁移。

## 前端影响

- 路径和成功响应字段不变，请求字段从 `{phone}` 改为 `{code}`。
- 小程序老会员绑定页必须直接提交微信 `getPhoneNumber` 返回的 `code`，不要先调用手机号授权接口换出手机号后再提交。
- 小程序老会员绑定页需要按 `CRM_LEGACY_MEMBER_NOT_FOUND` 展示“未查询到会员信息”或同义提示，不应当进入绑定成功态。
- 小程序老会员绑定页需要按 `CRM_LEGACY_BIND_CURRENT_MEMBER` 展示“手机号一致,无需绑定”或同义提示，不应当进入绑定成功态。

## 验证

- 本地新增/调整 `CrmMemberRepositoryTest` 覆盖：
  - 查不到会员手机号不写绑定并返回 `CRM_LEGACY_MEMBER_NOT_FOUND`。
  - 查询手机号命中当前会员时返回 `CRM_LEGACY_BIND_CURRENT_MEMBER`。
  - 命中其它会员手机号时绑定当前登录身份到目标会员档案。
  - 绑定记录写入目标会员原编号。

## 待发布

- 后端：`hellokitty-park-member-service`、`hellokitty-park-bff-service`
