# 2026-07-13 老会员正式切换工具

- 影响范围：生产数据切换运维工具
- 变更类型：无新增 API、无服务二进制变更
- 发布要求：无需 Jenkins；切换窗口从 `ops/legacy-member-import` 执行脚本

## 能力

1. `convert_legacy_member_exports.py`
   - 支持 `会员导出.xlsx`、`消费记录.xlsx`。
   - 账户文件同时兼容七列 `账户导出.xlsx` 和九列 `k币账户.xlsx`。
   - 九列 `k币账户.xlsx` 仅导入“卡币账户”；“活动币账户”只保留源统计，不进入会员余额或冻结余额。
   - 重复手机号仅保留首个会员的画像手机号和绑定，其余会员保留档案但手机号置空，避免违反活跃手机号唯一约束。
2. `prepare_legacy_member_cutover.py`
   - 一次生成会员画像、K币余额、历史订单导入产物。
   - 校验会员引用、消费金额、错误级问题和全部产物 SHA-256。
3. `run_legacy_member_cutover.py`
   - `freeze/unfreeze`：通过数据库角色只读默认值和连接重建冻结/恢复生产写入，并保留维护状态文件。
   - `inventory`：盘点订单、券、快速通和会员业务表。
   - `backup`：生成生产全库 custom dump，并校验写入冻结和 dump TOC。
   - `cleanup`：校验备份及确认口令后，在单事务内清理业务数据。
   - `import`：校验产物 SHA-256 后依次导入会员和历史消费订单。
   - `verify`：核对会员、绑定、成长值、订单、金额和 K 币余额，检查券与核销残留。
   - 九列 `k币账户.xlsx` 在 `import/verify` 前执行硬门禁：仅允许“卡币账户”进入明细和余额，并逐分核对有效/冻结卡币，活动币余额必须为 0。
   - `verify-new-user-gift`：迁移会员首次绑定小程序后，核对新人礼记录、活动配置券数、CRM 券和 promotion 券资产，任一不一致即阻断正式开放流量。

## 清理边界

- 清理：订单事实与支付记录、券实例与核销/发券流水、快速通票码与核销流水、会员档案和会员业务流水。
- 保留：券模板、三方券模板、券包、促销活动和规则、会员等级/权益/成长方案、后台账号与权限。
- 清理必须先执行 `backup`；数据库在备份前后或备份后发生写入时，工具会阻止后续清理。
- `backup` 会校验 PostgreSQL 服务端和 `pg_dump/pg_restore` 主版本；支持通过 `HKP_PG_DUMP/HKP_PG_RESTORE` 指定客户端，并自动发现 Homebrew `libpq`。
- `backup` 仅允许在 `freeze` 已生效时执行；`cleanup/import` 只在自己的维护会话中显式开启写入。
