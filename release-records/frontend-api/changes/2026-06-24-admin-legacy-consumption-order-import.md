# 2026-06-24 管理后台历史消费记录补入订单中心

- 影响范围：后端管理平台、`hkp-admin`
- 变更类型：UAT 历史数据导入 / 时区修正 / 无新增路径
- 影响接口：`GET /api/admin-config/orders`、`GET /api/admin-config/orders/{id}`、`GET /api/admin-config/orders/{id}/timeline`

## 背景

老系统会员迁移时，`消费记录.xlsx` 只回写了 `crm_member_profile.order_count/paid_amount_cent/last_order_at` 等消费汇总，没有把逐笔消费单写进 `park_order/park_order_item`，导致管理后台订单中心无法按 `KT*`、`LP*` 等历史单号查询；同时部分 `last_order_at` 在 UAT 中出现 `+8h` 偏移。

## 本次处理

1. 新增 `ops/legacy-member-import/import_legacy_consumption_orders.py`
   - 读取老系统 `消费记录.xlsx`
   - 生成 `legacy_consumption_orders.csv`
   - 生成 `load_import.sql`
2. `load_import.sql` 在导入时同步：
   - 以 `Asia/Shanghai (+08:00)` 时区写入 `occurred_at/paid_at/canceled_at`
   - 回正 `crm_member_profile.last_order_at`
   - 将历史消费单导入 `park_order`
   - 将正金额历史消费导入 `park_order_item`
   - 为订单详情时间线补 `LEGACY_IMPORT` 状态事件
3. 对零金额和负金额历史单，只导订单头，不伪造明细金额。

## 前端可见结果

- 管理后台订单中心可以按历史单号、时间范围查询已导入的老系统消费单。
- 会员档案里的 `last_order_at` 将按上海时区回正，不再整体偏移 `+8h`。
- 零金额或负金额历史单在订单详情里可能没有明细行，但订单头和时间线可查询。

## 发布与验证

- 本次无需发布服务二进制；执行的是 UAT、生产数据导入。
- 导入结果：
  - `park_order` 导入或回写 `145904` 单历史消费单
  - `park_order_item` 导入 `130933` 条正金额明细
  - `14971` 条零金额或负金额历史单仅导订单头，不伪造明细金额
- 样本订单回读：
  - `KT10977` -> `2020-05-01 12:36:34+08`, `MALL`, `FULFILLED`
  - `KT157459` -> `2026-06-15 16:25:03+08`, `DINING`, `FULFILLED`
  - `KT157475` -> `2026-06-15 19:55:24+08`, `TICKET`, `FULFILLED`
  - `KT157483` -> `2026-06-16 16:01:01+08`, `MALL`, `FULFILLED`
  - `KT157491` -> `2026-06-16 16:21:07+08`, `MALL`, `FULFILLED`
- 样本明细回读：
  - `KT10977` -> `SKU / 版权-树屋小铺 / 11600`
  - `KT157459` -> `DISH / 外出 / 38300`
  - `KT157475` -> `TICKET / 自营门票 / 43100`
  - `KT157483` -> `SKU / 版权-城堡廊桥店 / 33100`
  - `KT157491` -> `SKU / 版权-派对广场店 / 33100`
- 样本会员 `last_order_at` 回正：
  - `17311` -> `2026-06-16 16:58:34+08`
  - `LP00435193` -> `2026-06-15 19:55:24+08`
  - `68399` -> `2026-06-16 20:57:19+08`
  - `35161` -> `2026-06-16 16:21:07+08`
- 管理后台订单中心对应时间窗验证：
  - `created_at in [2026-06-15 00:00:00+08, 2026-06-17 00:00:00+08)` 且 `order_no like 'KT1574%'` 的历史订单共 `55` 单
- 生产执行与回滚文件：
  - 生产备份目录：`/opt/hellokitty-park/backups/legacy-order-import-20260624155910`
  - 同目录已保留：
    - `backup_crm_member_profile_before.csv`
    - `backup_park_order_before.csv`
    - `backup_park_order_item_before.csv`
    - `backup_park_order_status_event_before.csv`
    - `legacy_consumption_orders.csv`
    - `load_import.sql`
    - `backup_before_import.sql`
    - `rollback_from_backup.sql`
