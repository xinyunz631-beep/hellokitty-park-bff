# 管理后台会员卡和资产调整接口补齐

日期：2026-06-17

## 背景

hkp-admin 最新接口仓库比对后，会员工作台仍缺会员卡详情、会员卡运营、卡余额清零、手机号查重、资产调整任务，以及会员详情内券包作废接口。后端本次补齐这些管理端接口，全部使用真实会员档案、会员操作日志、会员导入任务和 CRM 会员券实例数据，不提供 mock 兜底。

## 涉及接口

- `GET /api/admin-config/members/profiles/phone-lookup`
- `GET /api/admin-config/members/cards/{cardNo}`
- `PATCH /api/admin-config/members/cards/{cardNo}/operation`
- `POST /api/admin-config/members/cards/{cardNo}/balance-clear/preview`
- `POST /api/admin-config/members/cards/{cardNo}/balance-clear/confirm`
- `GET /api/admin-config/members/asset-adjustments`
- `GET /api/admin-config/members/asset-adjustments/{taskId}`
- `POST /api/admin-config/members/asset-adjustments/upload`
- `POST /api/admin-config/members/asset-adjustments/{taskId}/submit`
- `GET /api/admin-config/members/asset-adjustments/{taskId}/errors`
- `PATCH /api/admin-config/marketing/coupon-packages/{id}/operation`

## 前端影响

- hkp-admin 可直接接入会员卡详情、卡操作、卡余额清零和资产调整任务闭环。
- 资产调整上传接口支持 JSON 和 `multipart/form-data`，后端只登记任务和参数，真实执行仍由后续 worker 承接。
- 券包操作按 `packageNo` 聚合包内真实券实例，只操作当前允许操作的券实例。

## 验证

- 本地 `mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- UAT 发布和接口匿名鉴权验证待本轮提交发布后回填。
