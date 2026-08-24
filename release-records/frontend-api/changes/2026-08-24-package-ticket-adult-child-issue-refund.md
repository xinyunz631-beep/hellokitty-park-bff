# 2026-08-24 套餐门票按成人儿童生产编码出票与失败整单退款

## 背景

家庭套餐 1088（2 大 1 小）门票子项需按生产票型向智游宝出 3 张票：当日成人票（1 日升级 2 日）`10940`、当日儿童票（1 日升级 2 日）`10941`，不再使用错误 PFT/套餐商品编码。套餐任一子项履约失败须整单退款并发送失败/退款短信，与门票出票失败逻辑一致。

## 行为变更

| 场景 | 变更前 | 变更后 |
| --- | --- | --- |
| `productType=package` 智游宝出票 | 单行 `zhiyoubaoGoodsCode`（常为错误编码） | 按出行人角色拆 3 单：`10940×2` + `10941×1`，编码来自票务目录 |
| 套餐智游宝出票失败 | 跳过自动退款 | 整单自动退款 + 创蓝失败短信 + 退款成功通知 |
| 套餐券/快速通子项失败 | 仅记日志，主单仍 `WAIT_USE` | 阻断门票出票（若子项先失败）或出票后检测失败并整单退款 |

## 影响模块

- `hellokitty-park-order-service`：`UnifiedOrderService`、`PackageOrderFulfillmentService`

## 验证

- `UnifiedOrderServiceTest`：套餐 3 票生产编码、失败退款
- `PackageOrderFulfillmentServiceTest`：5 用例通过

## 发布

待 Jenkins 发布 `order`（UAT 优先）。
