# 生产管理员账号编号去除 UAT 标识

## 影响范围

- 后端模块：`hellokitty-park-admin-config-service`
- 数据库迁移：`V101__rename_legacy_uat_admin_account.sql`
- 管理端登录账号：`admin`

## 行为调整

- 将生产遗留内部账号编号 `ACC_ADMIN_UAT` 改为 `ACC_ADMIN`。
- 保留登录名 `admin`、密码、展示名、账号状态、超级管理员标识和角色授权。
- 同步修正登录日志、操作审计、售后记录和导出任务中的历史账号编号与展示值。
- 迁移后旧 JWT/刷新令牌中的账号编号失效，`admin` 需要重新登录。

## 前端影响

- 登录用户名和密码不变。
- 操作人由 `ACC_ADMIN_UAT/admin` 显示为 `ACC_ADMIN/admin`。

## 发布验证

- 生产已备份、事务演练并执行 `V101`，全库 `ACC_ADMIN_UAT` 引用数为 0。
- 发布 `admin-config`，由 Flyway 记录 `V101` 迁移；脚本已保持幂等，重复执行不会重新改业务数据。
- 使用 `admin` 重新登录，确认账号与权限正常。
- 查看售后详情和操作审计，确认不再出现 `ACC_ADMIN_UAT`。
