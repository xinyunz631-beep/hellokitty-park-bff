# 小程序商城 BFF 空态稳定性修复

- 日期：2026-06-18
- 影响端：小程序、hkp-mp
- 类型：行为修复 / 空态兼容 / 去 500

## 背景

前端最新接口仓库记录了商城 BFF 读接口在 UAT 返回 500：`/api/bff/mall/home`、`/categories`、`/products`、`/recommendations`、`/gifts/available` 和 `/cart`。这些接口用于小程序商城首屏、列表和购物车展示，当前没有后台商城数据或 admin-config 源暂不可用时，应返回空结构让前端继续渲染空态，不能直接失败。

## 行为

| 方法 | Path | 调整后行为 |
| --- | --- | --- |
| GET | `/api/bff/mall/home` | 分类、推荐、商品、赠品任一来源失败时，对应模块返回空数组；整体仍返回 200 |
| GET | `/api/bff/mall/categories` | 源失败或无数据时返回 `PageResult` 空分页 |
| GET | `/api/bff/mall/products` | 源失败或无数据时返回 `PageResult` 空分页；`recommendationId` 无匹配仍按原逻辑返回空分页 |
| GET | `/api/bff/mall/recommendations` | 源失败或无数据时返回 `PageResult` 空分页 |
| GET | `/api/bff/mall/gifts/available` | 源失败或无可用赠品时返回 `PageResult` 空分页 |
| GET | `/api/bff/mall/cart` | 空购物车返回 `groups=[]`、`items=[]`、`summary.totalQuantity=0`；推荐商品源失败时 `recommendProducts=[]`，不影响购物车主体读取 |

## 保持严格的接口

- `GET /api/bff/mall/products/{spuId}` 仍会在商品不存在、未发布、下架或未开放小程序渠道时返回业务错误。
- `POST/PATCH/DELETE /api/bff/mall/cart/items/**` 仍按真实商品、SKU、库存和登录态校验，不做 mock 成功。

## 前端影响

- 小程序可以把商城展示页和购物车页切到真实 BFF；空数据按空态页面处理。
- 前端不需要新增降级参数，也不需要传用户标识。
- 接口仍要求 `Authorization: Bearer <accessToken>`；写接口继续要求签名头。

## 验证

- 本地已执行：`git diff --check` 通过。
- 本地已执行：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile` 通过。
- 已提交 `beb169c fix(bff): 修复商城空态500` 并推送 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `bff` 模块；运行进程 `hellokitty-bff` 已重启，health 返回 `200 UP`。
- UAT 登录态复验通过：
  - `GET /api/bff/mall/home` 返回 `200`、`success=true`、`code=OK`，`categories/recommendations/products/gifts` 均为空数组。
  - `GET /api/bff/mall/categories?page=1&size=5` 返回 `200`、`total=0`、`listSize=0`。
  - `GET /api/bff/mall/products?page=1&size=5` 返回 `200`、`total=0`、`listSize=0`。
  - `GET /api/bff/mall/recommendations?page=1&size=5` 返回 `200`、`total=0`、`listSize=0`。
  - `GET /api/bff/mall/gifts/available?orderAmountCent=6800&quantity=1&page=1&size=5` 返回 `200`、`total=0`、`listSize=0`。
  - `GET /api/bff/mall/cart` 返回 `200`、`groups=0`、`items=0`、`summary.totalQuantity=0`、`totalQuantity=0`、`recommendProducts=0`。
  - `GET /api/bff/mall/cart/count` 返回 `200`、`totalQuantity=0`。
