# 2026-08-25 小程序套餐结算价和赠品标识

## 背景

家庭套餐付费三项按 390 / 400 / 298 结算，速享卡、见面会、剧场优惠卡、商品抵扣券是赠品。小程序购票菜单、商品详情、订单列表/详情/子项详情需要同一套结算价和赠品标识，用来打「赠品」标签、展示结算价、退款时置灰。

## 影响接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/bff/purchase/menus` | 购票菜单项新增 `packageItems[]` |
| GET | `/api/bff/purchase/menus/{menuNo}` | 购票详情同样返回 `packageItems[]` |
| GET | `/api/bff/tickets/products` | 列表 `packageItems[]` / `packageInfo.items[]` 带结算价和赠品 |
| GET | `/api/bff/tickets/products/{productCode}` | 商品详情同上 |
| GET | `/api/bff/tickets/packages/{productCode}` | 套餐专用详情同上 |
| GET | `/api/bff/orders`、`/api/bff/orders/{orderNo}`、`/detail` | 订单 `packageItems[]` 带结算价和赠品 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 子项详情同样带 |

## 字段约定

套餐子项（菜单 `packageItems[]`、商品 `packageItems[]`/`packageInfo.items[]`、订单 `packageItems[]`）统一增加：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `unitOriginalPriceCent` | number | 原价（分） |
| `unitSettlePriceCent` | number | 结算价（分）；赠品固定 `0` |
| `gift` | boolean | `true` 表示赠送项目 |
| `giftText` | string | 赠品为 `赠品`，付费项为空串 |
| `giftLabel` | string | 仅订单伪子项有，与 `giftText` 相同，方便角标 |

家庭套餐现网口径：

| 子项 | 结算价 | gift |
| --- | --- | --- |
| 餐饮家庭套餐 | 39000 | false |
| 指定日二日门票 | 40000 | false |
| 环球之旅亲子旅拍 | 29800 | false |
| 速享卡 / 见面会 / 剧场优惠卡 / 商品抵扣券 | 0 | true |

## 前端影响（hkp-mp）

1. 购票菜单、套餐详情、确认页、订单列表、订单明细、子项详情都读同一套 `gift` / `giftText` / `unitSettlePriceCent`。
2. `gift=true` 时展示「赠品」标识，金额按 0 或划掉原价；不要当成可退款项。
3. 订单退款勾选：`canRefund=false` 且 `giftText=赠品` 时置灰，文案「赠送项目不退款」。
4. 不要只改详情页；列表和菜单也要打标。

## 发布模块

- `order`
- `bff`
- `common`（随 bff 一起）
- 本轮不改 hkp-mp 代码，由小程序按新字段渲染
