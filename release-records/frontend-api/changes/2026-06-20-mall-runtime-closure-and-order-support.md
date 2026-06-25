# 商城真实链路与售后评价能力补齐

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`6cca4bc feat(mall): 补齐商城内部读链路与售后评价能力`
- 发布环境：UAT
- 影响端：小程序 / hkp-mp / admin-config 内部 BFF 读链路
- 变更类型：新增接口 / 真实链路补齐 / 商城脏值净化

## 变更摘要

这轮把商城展示、收藏、评价、售后、物流和订单评价的真实链路补齐到了当前 `uat`：

- `admin-config` 新增 BFF 内部公开别名：
  - `/api/admin-config/mini-program/mall/**`
  - `/api/admin-config/mini-program/orders/reviews`
- `BFF` 商城展示读接口统一改走内部别名，不再依赖旧的空数组兜底
- `BFF` 新增商城评价、订单售后、物流和订单评价接口
- `BFF` 商城收藏改走 member-service 真实收藏事实链路
- 商城运行态统一加了 `MallRuntimeSanitizer`，会清理占位图、占位文案、默认规格和脏 HTML/文本片段

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/mini-program/mall/products` | 不存在 | 新增 BFF 内部商城商品列表公开别名，只返回 `published/onSale/miniProgram` 商品 | `hkp-mp` 商城首页、分类、列表、推荐位聚合统一走真实链路 |
| GET | `/api/admin-config/mini-program/mall/products/{id}` | 不存在 | 新增 BFF 内部商城商品详情公开别名；非可售商品返回 `BFF_MALL_PRODUCT_NOT_AVAILABLE` | 商品详情页改按真实可售状态处理 |
| GET | `/api/admin-config/mini-program/mall/categories` | 不存在 | 新增 BFF 内部商城分类公开别名 | 分类页不再依赖 mock |
| GET | `/api/admin-config/mini-program/mall/categories/tree` | 不存在 | 新增 BFF 内部商城分类树公开别名 | 商城首页分类和筛选树改走真实链路 |
| GET | `/api/admin-config/mini-program/mall/recommendations` | 不存在 | 新增 BFF 内部商城推荐位公开别名 | 推荐位和货架改走真实链路 |
| GET | `/api/admin-config/mini-program/mall/gifts` | 不存在 | 新增 BFF 内部商城赠品规则公开别名 | 赠品规则按真实发布窗口过滤 |
| GET | `/api/admin-config/mini-program/orders/reviews` | 不存在 | 新增 BFF 内部商城评价查询公开别名 | 订单评价草稿和“我的评价”查重改走真实链路 |
| POST | `/api/admin-config/mini-program/orders/reviews` | 不存在 | 新增 BFF 内部商城评价提交公开别名 | 小程序商城评价提交进入后台待审核 |
| GET | `/api/bff/mall/reviews` | 不存在 | 新增商城商品评价列表接口 | 商品详情评价区可读取真实审核通过评价 |
| GET | `/api/bff/mall/reviews/mine` | 不存在 | 新增当前用户已提交商城评价查询接口 | 订单页可判断是否还待评价 |
| GET | `/api/bff/mall/favorites` | Redis 本地收藏快照 | 改为 member-service 收藏事实链路，实时结合商城商品判定 `invalid` | 收藏页和会员中心收藏数改读真实收藏链路 |
| POST | `/api/bff/mall/favorites` | 只接受 `productId` | 兼容 `productId/spuId` 二选一，并严格校验商品可售状态 | 前端可以继续传历史 `productId`，也可传 `spuId` |
| GET | `/api/bff/orders/{orderNo}/aftersales/types` | 不存在 | 新增商城订单售后类型接口 | 售后类型页可走真实接口 |
| GET | `/api/bff/orders/{orderNo}/aftersales/draft` | 不存在 | 新增商城订单售后草稿接口 | 售后申请页可走真实接口 |
| POST | `/api/bff/orders/{orderNo}/aftersales` | 不存在 | 新增商城订单售后提交接口 | 售后申请提交流程改走真实接口 |
| GET | `/api/bff/orders/aftersales` | 不存在 | 新增当前会员商城售后列表接口 | 售后列表页可走真实接口 |
| GET | `/api/bff/orders/{orderNo}/aftersales/progress` | 不存在 | 新增商城订单售后进度接口 | 售后进度页可走真实接口 |
| GET | `/api/bff/orders/{orderNo}/logistics` | 不存在 | 新增商城订单物流接口 | 物流详情页可走真实接口 |
| GET | `/api/bff/orders/reviews/draft` | 不存在 | 新增订单评价草稿接口 | 订单评价页可读取真实可评价商品 |
| POST | `/api/bff/orders/reviews` | 不存在 | 新增订单评价提交接口 | 订单评价提交改走真实接口 |

## 请求/响应和行为变化

- 商城展示链路：
  - `BFF` 读取 `admin-config` 内部公开别名
  - `admin-config` 只返回 `published/onSale/miniProgram` 数据
  - `BFF` 源接口失败时直接返回 `BFF_MALL_SOURCE_UNAVAILABLE`
- 商城收藏：
  - `POST /api/bff/mall/favorites` 现在兼容 `productId` 或 `spuId`
  - `favoriteCount` 不再信任 CRM 旧统计值，改按当前真实收藏列表 `totalCount` 覆盖
- 商城评价：
  - 列表只返回审核通过评价
  - “我的评价”按当前 token 用户汇总已提交订单评价
- 订单售后/物流/评价：
  - 全部只服务商城订单
  - 返回结构化草稿、进度、物流和评价数据，供 `hkp-mp` 对接真实页

## 前端影响

- `hkp-mp` 商城页、评价页、售后页、物流页、评价提交流程可以继续去掉 mock，直接走真实接口
- 商城源不可用时，前端不能再把结果当成“空态”，要按业务错误 `BFF_MALL_SOURCE_UNAVAILABLE` 处理
- 收藏按钮如果拿的是 `spuId`，现在可直接传，不必先映射成旧 `productId`

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=OrderAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-member-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 已通过服务器侧 Jenkins job shell fallback 发布 `member`、`admin-config`、`bff`
  - 服务内网健康检查最终恢复：
    - `127.0.0.1:8083/actuator/health` -> `UP`
    - `127.0.0.1:8086/actuator/health` -> `UP`
    - `127.0.0.1:8080/actuator/health` -> `UP`
- UAT 外部探针：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` -> `200 {"groups":["liveness","readiness"],"status":"UP"}`
  - 匿名 `GET /api/admin-config/mini-program/mall/categories?page=1&size=1` -> `200`，返回真实分类页数据
  - 匿名 `GET /api/admin-config/mini-program/orders/reviews?page=1&size=1` -> `200`，返回空页 `{"total":0,"list":[],"page":1,"current":1,"pageSize":1}`
  - 匿名 `GET /api/bff/mall/reviews?productId=SMOKE` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/orders/aftersales` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/orders/reviews/draft?orderNo=SMOKE` -> `401 AUTH_TOKEN_MISSING`

## 备注

- 本次运行时代码同时包含数据库脚本：
  - `V44__create_crm_member_favorite_product.sql`
- `/api/admin-config/mini-program/**` 虽然是公开路径，但只作为 BFF 内部转发别名设计，不是 `hkp-admin` 直接消费入口。
