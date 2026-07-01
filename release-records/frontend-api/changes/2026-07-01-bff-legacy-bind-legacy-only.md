# 老会员绑定仅允许命中老会员档案

日期：2026-07-01

## 背景

`POST /api/bff/crm/legacy-bind` 原实现只校验手机号非空，然后直接生成 `LEGACY_手机号` 写入 `crm_legacy_member_bind`，导致非老会员手机号也会返回绑定成功。

## 变更

- `POST /api/bff/crm/legacy-bind` 先按手机号查询 active 会员档案。
- 仅当手机号归属老会员导入档案时允许绑定：
  - `appId=LEGACY_IMPORT`；或
  - `externalUserId` 以 `LEGACY:` 开头。
- 非老会员手机号不创建当前会员档案、不写 `crm_legacy_member_bind`，返回：
  - `success=false`
  - `code=CRM_LEGACY_MEMBER_NOT_FOUND`
  - `message=未查询到老会员信息`
- 命中老会员时复用手机号授权自动绑定口径：
  - 软删除当前微信/支付宝临时档案。
  - 将当前登录身份绑定到老会员档案。
  - 保留老会员 `memberNo`、等级、积分、储值余额、消费汇总等已写在老会员档案上的资产。
  - 补齐 `crm_legacy_member_bind` 和 `crm_member_stat` 兜底记录。
- `crm_legacy_member_bind.legacy_member_no` 改为使用老会员原编号，不再写 `LEGACY_手机号`。
- 历史订单仍按老系统消费导入数据保留，不在本次绑定接口中逐单迁移。

## 前端影响

- 路径、请求字段和成功响应字段不变。
- 小程序老会员绑定页需要按 `CRM_LEGACY_MEMBER_NOT_FOUND` 展示“未查询到老会员信息”或同义提示，不应当进入绑定成功态。

## 验证

- 本地新增/调整 `CrmMemberRepositoryTest` 覆盖：
  - 非老会员手机号不写绑定并返回 `CRM_LEGACY_MEMBER_NOT_FOUND`。
  - 命中老会员手机号时绑定当前登录身份到老会员档案。
  - 老会员绑定记录写入原老会员编号。

## 待发布

- 后端：`hellokitty-park-member-service`、`hellokitty-park-bff-service`
