# 管理端操作人口径改为账号编号/登录名

## 背景

生产年卡详情的激活流水里显示 `system`，原因是年卡激活接口没有使用控制台登录态写操作人，回落到了后端默认值。管理端其他部分已拿登录态的操作人也存在返回昵称的口径，不利于排查。

## 调整

| 范围 | 调整前 | 调整后 | 前端影响 |
| --- | --- | --- | --- |
| 年卡激活 | `activatedBy`、`activationLogs[].operator`、`statusLogs[].operator` 可能为 `system` 或前端传值 | 后端固定读取控制台登录态，写入 `账号编号/登录名` | 详情弹窗直接展示返回值即可 |
| 票码作废/补发/后台人工核销 | 未传 `operator` 时可能写 `system` 或 `当前用户` | 后端优先读取控制台登录态，写入 `账号编号/登录名` | 前端无需传 `operator` |
| 系统配置、全局常量、导出中心 | 已登录操作可能写昵称或前端传值 | 后端统一写控制台登录态 `账号编号/登录名` | 列表/详情操作人展示更稳定 |
| 操作审计兼容视图 | `operator` 优先展示昵称 | `operator` 展示 `账号编号/登录名` | 审计列表按新口径展示 |

## 数据清洗

新增 `V62__normalize_admin_operator_names.sql`：

- 清洗 `admin_access_operation_audit_log.operator_display_name` 为 `operator_account_no/operator_username`。
- 对已激活年卡中 `system` 的激活流水，用同一请求路径和激活时间附近的操作审计记录回填真实控制台登录人。
- 无法从操作审计精确匹配登录人的历史记录不做猜测性覆盖。

## 验证

- 本地 `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile` 通过。
- 待发布 `admin-config` 后执行 `V62`。
- 用生产问题年卡 `HKPYP202606251954535B71977A` 回查详情，应看到激活流水操作人为控制台 `账号编号/登录名`，不再是 `system`。
