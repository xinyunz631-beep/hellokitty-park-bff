# 2026-08-20 套餐拆单后小程序订单列表返回子单

## 背景

1088 家庭套餐支付后会拆出餐饮/门票/旅拍等子单。控制台订单明细已能看到多笔子单，但小程序「我的订单」原先过滤 `parent_order_no IS NULL`，只返回套餐主单。UAT 实单确认后改为列表返回子单。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/orders` | 登录 | 拆单完成后列表返回子单，不再返回套餐主单 |
| GET | `/api/bff/orders**` 分页/Tab 计数 | 登录 | 与列表同一可见性：待付款仍看未拆主单；已拆主单不进列表和角标 |
| GET | `/api/bff/orders/{orderNo}` | 登录 | 主单、子单详情仍可按单号访问 |

## 字段约定

- 子单 `parentOrderNo` 指向主单，`orderType` 为 `DINING/TICKET/PHOTO/FAST_PASS/MASCOT/THEATER/MALL_COUPON`。
- 套餐主单 `orderType=package`、`parentOrderNo` 为空；支付完成且已有子单后，列表不再返回该主单。
- 未支付、尚未拆出子单的主单仍出现在列表，保证待付款可付。
- 本轮不改 `hkp-mp`；现有列表按 `items[]` 展示子单商品名即可。

## 前端影响

- 小程序「我的订单」一套餐购买后应出现多张子单（餐饮、门票、旅拍等），不再只显示「家庭套餐1088元」一张。
- 不要把 `productType=package` 主单和 combo 套票混用。
