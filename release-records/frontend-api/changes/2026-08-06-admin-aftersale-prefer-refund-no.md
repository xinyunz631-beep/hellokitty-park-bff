# 管理端售后退款台优先展示 RF 退款号

## 变更

- 售后退款列表/详情的 `aftersaleNo` 优先展示业务退款号 `RF202…` / `RFOPS…`，不再默认露出内部申请号 `AFTERSALE_…`。
- 审核主键仍为 `id`（内部 `recordId`）；当展示号与内部号不同时，额外返回 `aftersaleRecordId`。
- 列表检索支持按 `RF…` 退款号关键字匹配。
- 历史已完成售后读时纠正，无需洗库。

## 接口

- `GET /admin-api/.../aftersales`
  - `aftersaleNo`：优先 `RF202…` 退款号；无退款号时回退内部申请号
  - `id`：内部售后主键（审核仍用此字段）
  - `aftersaleRecordId`：可选，展示号与内部号不同时返回
  - `refundNo`：有关联退款流水时回填

## 发布模块

- `admin-config`
