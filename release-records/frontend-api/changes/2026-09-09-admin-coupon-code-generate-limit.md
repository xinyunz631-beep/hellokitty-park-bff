# 管理端券码单次生成上限调整为 10 万

日期：2026-09-09

## 背景

运营生成合作门票兑换码时，表单可填超过 500 张，但后端 `MAX_CODE_BATCH_SIZE=500` 会静默截断，导致每次批次台账只有 500 张。

## 变更

- `POST /api/admin-config/marketing/coupon-codes/generate`、`import` 单次上限改为 100000。
- 超过上限返回 `ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE`，不再静默截成 500。
- 单次超过 200 张时响应数组为空，避免把十万条记录塞回浏览器；实际张数以请求 `generateTotal` 和批次台账为准。
- 券码导出上限同步到 100000 行。

## 前端影响

- 生成总量表单 `max` 改为 100000。
- 生成请求超时放到 10 分钟；大批次请保持弹窗打开。
- 成功提示按提交的 `generateTotal` 显示张数，不要只看响应数组长度。
- 超过 100000 会收到 `ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE`。

## 验证

- 生成 2 张：响应仍返回 2 条记录，短兑换码写入 `promotion_coupon_exchange_code`。
- 生成 501 张：不再被截成 500，批次台账总量为 501。
- 生成 100001 张：业务错误，不写库。
