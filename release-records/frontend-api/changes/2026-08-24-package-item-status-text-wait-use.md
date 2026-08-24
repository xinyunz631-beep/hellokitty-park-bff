# 2026-08-24 套餐子项状态文案改为待使用 / 待入园

## 背景

小程序套餐明细把未用子项显示成「未核销」，会员不好理解。

## 变更

`packageItems[].statusText` / `packageDetail.items[].statusText`：

| status | 门票 | 券 / 快速通 / 餐饮 / 旅拍 |
| --- | --- | --- |
| UNUSED | 待入园 | 待使用 |
| USED | 已入园 | 已使用 |
| REFUNDING | 退款中 | 退款中 |
| REFUNDED | 已退款 | 已退款 |

`status` 枚举不变，仍是 `UNUSED/USED/PARTIAL/FAILED/REFUNDING/REFUNDED`。

## 前端

直接展示后端 `statusText`，不要把 `UNUSED` 再译成「未核销」。
