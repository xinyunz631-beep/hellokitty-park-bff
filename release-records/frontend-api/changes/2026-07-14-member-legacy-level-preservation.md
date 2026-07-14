# 迁移老会员保留源等级

## 背景

老会员正式迁移制品已正确写入 `L1/L2/L3`，但 member-service 读取画像时会按新系统成长值门槛重新计算并回写等级。因老系统等级与新成长值门槛不等价，已出现高级老会员登录后被降为初级。

## 修复

- `LEGACY_` 会员以已持久化的 `level_code` 为正式迁移等级。
- 查询老会员时不再按 `growth_value` 向下覆盖等级。
- 老会员的下一等级按 `level_no` 向后查找，避免高级会员因成长值低而回显中级。
- 普通新会员仍保持现有的成长值推导与升级逻辑。

## 影响接口

- `GET /api/bff/crm/center`
- `GET /api/bff/crm/profile`
- `POST /api/bff/auth/mini-program/phone/authorize`

响应字段不变，`levelCode/levelName/nextLevelCode/nextLevelName/nextLevelGrowth` 的迁移会员语义修正。

## 前端行动

无需修改请求或响应字段。发布 member-service 后重新进入会员中心，即应显示正式迁移等级。

## 验证

- `LEGACY_L3 + growth=0` 仍返回 L3，不执行等级 UPDATE。
- `LEGACY_L2 + growth=0` 下一等级返回 L3。
- 普通 `L3 + growth=0` 仍按原逻辑修正为 L1。
- `CrmMemberRepositoryTest`：19 个用例通过。

## 发布与数据回补

- 2026-07-14 已发布 `hellokitty-park-member-service`；生产进程于 21:31 重启，健康状态 `UP`，部署 JAR 与 Jenkins 构建哈希一致。
- 已从正式制品回补 `LEGACY_10215` 和 `LEGACY_LP00383093` 为 L3，并删除 2 个会员画像 Redis 缓存。
- 回补后通过生产 member-service 内部接口再次读取，两人均返回 `levelCode=L3/levelName=高级会员`，数据库未再被降级回写。
