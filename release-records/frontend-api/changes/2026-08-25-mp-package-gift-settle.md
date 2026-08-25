# 2026-08-25 小程序套餐结算价和赠品标识

## 背景

家庭套餐付费三项按 390 / 400 / 298 结算，速享卡、见面会、剧场优惠卡、商品抵扣券是赠品。小程序购票菜单、商品详情、订单列表/详情/子项详情用同一套字段打「赠品」标签、展示结算价、退款置灰。

无新路径，无鉴权变化。相关接口仍是 **登录 GET，不签名**。

## 影响接口与新增字段

只改响应，不改入参。非套餐商品的 `packageItems` 为空数组 `[]`，前端按有无数组渲染即可。

### 1. 购票菜单 / 详情（本次新挂 `packageItems[]`）

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| GET | `/api/bff/purchase/menus` | 登录 |
| GET | `/api/bff/purchase/menus/{menuNo}` | 登录 |

菜单项根上新增：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `packageItems` | array | 套餐才有子项；非套餐 `[]` |

`packageItems[]` 每项：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `itemNo` | string | 子项编号，如 `PKG_ITEM_DINING_1` |
| `itemType` | string | `DINING` / `TICKET` / `PHOTO` / `FAST_PASS` / `MASCOT` / `THEATER` / `MALL_COUPON` |
| `itemTypeText` | string | 餐饮 / 门票 / 旅拍 等 |
| `itemName` | string | 子项名称 |
| `quantity` | number | 数量 |
| `unitOriginalPriceCent` | number | 原价，分 |
| `unitSettlePriceCent` | number | 结算价，分；赠品固定 `0` |
| `gift` | boolean | `true` = 赠送项目 |
| `giftText` | string | 赠品为 `赠品`，付费项为 `""` |

### 2. 票务商品列表 / 详情 / 套餐详情

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| GET | `/api/bff/tickets/products` | 登录 |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 |
| GET | `/api/bff/tickets/packages/{productCode}` | 登录 |

`packageItems[]` 与 `packageInfo.items[]` 是同一套子项。原有子项字段保留，**新增**：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `unitOriginalPriceCent` | number | 原价，分 |
| `unitSettlePriceCent` | number | 结算价，分；赠品固定 `0` |
| `gift` | boolean | `true` = 赠送项目 |
| `giftText` | string | 赠品为 `赠品`，付费项为 `""` |

这两个数组都要读，不要只改其中一个。

### 3. 订单列表 / 详情 / 子项详情

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| GET | `/api/bff/orders` | 登录 |
| GET | `/api/bff/orders/{orderNo}` | 登录 |
| GET | `/api/bff/orders/{orderNo}/detail` | 登录 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 登录 |

`packageItems[]`（与 `packageDetail.items[]` / `packageDetail.packageItems[]` 同一批）**新增或固定语义**：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `unitOriginalPriceCent` | number | 原价，分；优先跟目录 |
| `unitSettlePriceCent` | number | 结算价，分；优先跟目录，旧单也会覆盖成新目录价 |
| `gift` | boolean | `true` = 赠送项目 |
| `giftText` | string | 赠品为 `赠品`，付费项为 `""` |
| `giftLabel` | string | 仅订单伪子项有，与 `giftText` 相同，给角标用 |
| `canRefund` | boolean | 赠品固定 `false` |
| `canRefundText` | string | 赠品为 `赠送项目不退款` |
| `refundableQuantity` | number | 赠品固定 `0` |

## 约束

1. `gift === true` 时：`unitSettlePriceCent === 0`，`giftText === "赠品"`，订单里还有 `giftLabel === "赠品"`。
2. 赠品不可退：`canRefund === false`，勾选退款后端拒绝，错误码 `ORDER_REFUND_ITEM_INVALID`，文案 `赠送项目不退款`。
3. 前端不要把赠品行从列表删掉，置灰即可。
4. 菜单、商品、确认页、订单列表、订单详情、子项详情都读同一套字段，不要只改详情。
5. 路径、方法、鉴权、入参不变。

## 家庭套餐现网口径（`HKP-PKG-FAMILY-1088`）

| 子项 | `unitSettlePriceCent` | `gift` |
| --- | --- | --- |
| 餐饮家庭套餐 | 39000 | false |
| 指定日二日门票 | 40000 | false |
| 环球之旅亲子旅拍 | 29800 | false |
| 速享卡 / 见面会 / 剧场优惠卡 / 商品抵扣券 | 0 | true |

## 示例

```json
{
  "itemNo": "PKG_ITEM_MASCOT_5",
  "itemName": "80元明星见面会（派对秀场）",
  "unitOriginalPriceCent": 8000,
  "unitSettlePriceCent": 0,
  "gift": true,
  "giftText": "赠品",
  "giftLabel": "赠品",
  "canRefund": false,
  "canRefundText": "赠送项目不退款",
  "refundableQuantity": 0
}
```

`giftLabel` 只出现在订单伪子项；菜单和商品详情没有这个字段。

## 发布

- UAT 已发 `order`、`bff`（`common` 打进 bff）、`admin-config`
- 本轮不发 PROD
- 本轮不改 hkp-mp，小程序按本文字段渲染
