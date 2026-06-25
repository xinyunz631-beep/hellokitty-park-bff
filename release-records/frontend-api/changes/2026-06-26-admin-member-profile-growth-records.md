# 管理端会员详情成长值记录字段补齐

## 背景

生产排查会员详情时发现，管理端会员详情抽屉的“成长值记录”页签读取 `ProfileView.growthRecords`，但后端 `GET /api/admin-config/members/profiles/{memberNo}` 只返回了 `pointsRecords`，没有返回独立的 `growthRecords` 字段，导致成长值记录页签显示空态。

生产样本：

- `MBR_29B3A20947424A41`：数据库 `admin_member_growth_record` 已有 `GROWTH_PAY_TKT202606242018520E6F4B23`、`GROWTH_PAY_TKT202606181516448D71CD09`，详情响应的 `pointsRecords` 可见，但 `growthRecords` 缺失。
- `MAL20260626011408804187F7`：订单实际归属 `MBR_A1330DA3B4AD4BF5`，已有 `GROWTH_PAY_MAL20260626011408804187F7`，成长值和积分均为 `15`。

## 变更

- `GET /api/admin-config/members/profiles/{memberNo}` 的 `ProfileView` 新增 `growthRecords[]`。
- `growthRecords[]` 复用 `admin_member_growth_record`，按当前会员 `memberNo` 查询，字段同成长值记录列表 `GrowthRecordView`。
- 保留原有 `pointsRecords[]`，仍作为积分/K 币流水视图，避免影响“积分记录”页签。

## 前端影响

- hkp-admin 会员详情“成长值记录”页签可继续读取 `record.growthRecords`。
- “积分记录”页签继续读取 `record.pointsRecords`。
- 无新增接口路径，无鉴权变化。

## 验证

- 生产只读核对：`MBR_29B3A20947424A41` 数据库有 2 条成长值流水，当前详情响应缺 `growthRecords` 字段。
- 生产只读核对：`MAL20260626011408804187F7` 已入账到 `MBR_A1330DA3B4AD4BF5`，`growth_value=15`、`points_value=15`。
- 本地 `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile` 通过。
