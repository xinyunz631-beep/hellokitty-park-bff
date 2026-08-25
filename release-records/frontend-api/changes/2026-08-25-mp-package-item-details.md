# 2026-08-25 小程序套餐子项餐饮明细和券明细

## 背景

家庭套餐餐饮按最终套餐结构展示分类明细，两个 POS 兑换券的券明细也要出现在产品套餐子项上。无新路径，无鉴权变化。

## 影响接口

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| GET | `/api/bff/purchase/menus` | 登录 |
| GET | `/api/bff/purchase/menus/{menuNo}` | 登录 |
| GET | `/api/bff/tickets/products` | 登录 |
| GET | `/api/bff/tickets/products/{productCode}` | 登录 |
| GET | `/api/bff/tickets/packages/{productCode}` | 登录 |
| GET | `/api/bff/orders` | 登录 |
| GET | `/api/bff/orders/{orderNo}` | 登录 |
| GET | `/api/bff/orders/{orderNo}/detail` | 登录 |
| GET | `/api/bff/orders/{orderNo}/package-items/{itemNo}` | 登录 |

`packageItems[]` / `packageInfo.items[]` 新增：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `includes` | string[] | 扁平明细，兼容旧展示；餐饮是菜品行，旅拍券是券明细行 |
| `itemDetails` | array | 分类明细，优先用这个渲染 |

`itemDetails[]` 每组：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `category` | string | 餐饮为 `饮品` / `主食` / `小食` / `甜品` / `赠品`；电子券为 `券明细` |
| `items` | array | 该分类下的明细行 |

`itemDetails[].items[]` 每行：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | string | 名称 |
| `quantity` | number | 数量 |
| `unit` | string | 单位，如 `瓶` / `份` / `个` |
| `text` | string | 已拼好的展示文案，如 `KT 矿泉水 1 瓶` |

菜单接口这次一并回传 `includes` / `itemDetails`。商品和订单接口原来就有 `includes`，本次补齐分类结构。

## 家庭套餐现网口径

餐饮 `PKG_ITEM_DINING_1`：

- 饮品：KT 矿泉水 1 瓶、可乐 2 罐
- 主食：KITTY 主题套餐、山笋扣肉套餐、彩虹乐园儿童套餐各 1 份
- 小食：脆皮炸鸡拼曲薯 1 份
- 甜品：主题蛋糕 1 份
- 赠品：定制凯蒂猫双层饮料杯 1 个、定制主题徽章 1 个

旅拍 POS 兑换券 `PKG_ITEM_PHOTO_3`：

- 券明细：VIP免排队 3人（身高>90cm）、儿童驾照 1份、7寸照片 3张、水晶框 3个/封面 1个

明星见面会 `PKG_ITEM_MASCOT_5`：

- 套餐子项明细：见面会核销3次；明星见面会合影券一张，仅限三人一起合影，可参考节目单任选一场

这两个 POS 商品编码仍是 `20100073929`、`11406073736`，不进商城。

## 前端约束

1. 有 `itemDetails` 时按 `category` 分组渲染，行文案优先读 `text`。
2. 没有 `itemDetails` 时回退 `includes[]`。
3. 餐饮明细里的「赠品」是套餐内赠杯/徽章，和子项根上的 `gift` 不是一回事。
4. 路径、方法、鉴权、入参不变。

## 发布

- UAT 已发 `admin-config,order,bff,hkp-admin`（`beb370ff` / `8adc95f`）
- 本轮不发 PROD
