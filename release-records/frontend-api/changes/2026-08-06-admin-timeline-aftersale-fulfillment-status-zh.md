# 订单时间线售后/履约状态中文

## 变更

- 时间线 `aftersale` 事件状态改走售后枚举：`pendingReview` → `待审核`。
- 履约行 `REFUNDED` → `已退款`，不再露出英文枚举。
- 售后时间线 `bizNo` 优先 `payload.aftersaleNo`（`RF…`）。

## 接口

- `GET /admin-api/.../orders/{id}/timeline`
  - `events[].eventStatusDisplay`：待审核/已退款中文
  - `events[].bizNo`：售后行优先 RF 展示号

## 发布模块

- `admin-config`
