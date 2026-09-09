# 管理后台会员详情支持调整等级

日期：2026-09-09

## 背景

会员档案详情已有调级接口 `PATCH /api/admin-config/members/profiles/{memberNo}/operation`（`operationType=adjustLevel`）和等级异动分页，但控制台详情抽屉没有入口，运营只能看「等级异动」空表，不能改等级。

## 变更

- 控制台会员详情、等级异动页、列表操作增加「调整等级」入口，调用既有调级接口。
- 调级时校验目标等级存在且不能与当前等级相同；相同则 `ADMIN_MEMBER_LEVEL_UNCHANGED`。
- 等级异动记录从操作日志的 `before/after` 快照补齐变更前/后等级名，避免只显示「未记录」。
- 调级成功后删除小程序会员资料 Redis 缓存，避免 15 分钟内仍读到旧等级。

## 前端影响

- 无新接口。沿用 `PATCH /api/admin-config/members/profiles/{memberNo}/operation`。
- 请求：`operationType=adjustLevel`、`targetLevelCode`、`targetLevelName`、`reason`（必填）、`remark`。
- 成功后刷新会员详情和「等级异动」分页。
- 目标等级与当前相同：错误码 `ADMIN_MEMBER_LEVEL_UNCHANGED`。

## 验证

- 打开会员详情 → 调整等级 → 选择非当前等级 → 填写原因提交。
- 详情顶部等级文案更新；「等级异动」出现一条「调级」，变更前/后有值。
- 选择当前等级提交被拦截。
