# 待审核售后单号改为 RF 业务号

## 变更

- 新建售后申请不再生成 `AFTERSALE_…`，统一使用 `RF202…` 业务号。
- 管理端售后退款台对待审核单优先展示 `payload.aftersaleNo` / 退款号 `RF…`。
- 历史 `AFTERSALE_` 主键保留作审核 `id`；可在 payload 回填 `aftersaleNo` 纠正展示。

## 接口

- `GET /admin-api/.../aftersales`
  - 待审核 `aftersaleNo` 显示 `RF202…`
  - `id` 仍可能是历史 `AFTERSALE_…`（审核继续用 `id`）

## 发布模块

- `order`
- `admin-config`
