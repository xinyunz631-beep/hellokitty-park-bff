# 订单时间线退款原因枚举中文

## 变更
- 订单详情时间线：退款 `remark` 对 `ZHIYOUBAO_ISSUE_FAILED` 等内部原因码输出中文说明
- 退款事件补充 `eventStatusDisplay`（如 SUCCESS → 退款成功）
- 出票失败/自动退款相关 `eventType` 补充中文事件名

## 前端适配
- 时间线优先展示 `eventStatusDisplay`，`remark` 直接使用后端已翻译文案

## 发布模块
- `admin-config`
- `hkp-admin`
