# 套餐伪子单 UAT 发布

- 日期：2026-08-20
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `b4a858ca`
- Jenkins：[hellokitty-park-uat-deploy #53](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/53/) `SUCCESS`，约 118s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_BFF`

## 本次变更

- 套餐支付后不再拆真实 `park_order` 子单，只写 `park_package_fulfillment` 伪子单。
- 订单明细 `packageDetail.items[]` 每项带二维码、状态和商品快照。
- 新增 `GET /api/bff/orders/{orderNo}/package-items/{itemNo}`，点击套餐商品进入伪子单详情。
- 小程序「我的订单」恢复只返回套餐主单。

## 产物

- order jar SHA-256：`cc4dfd29f7b96aeca4d9afdbe2c73ca0c4bd6d8d47075f4c78dad661fa28c9f2`
- bff jar SHA-256：`a730b6bbfadf4c977b8d13798ae8d1fadc96e25c72f426da645e7e243595c517`

## 验证证据

- 本地：`PackageOrderFulfillmentServiceTest` 2 个用例、`OrderLifecycleMapperXmlTest` 5 个用例通过；`order/bff` compile 通过。
- Jenkins #53：`GIT_BRANCH=uat`，`DEPLOY_ORDER=true`，`DEPLOY_BFF=true`；工作区 `uat` 重置到 `b4a858c`。
- Supervisor：`hellokitty-order` / `hellokitty-bff` 均为 `RUNNING`。
- 本机健康检查：order `:8081`、bff `:8080` 均为 `UP`。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `e5878ad2` 后重新发布 `order,bff`，或按上一版 `uat` 提交再发 Jenkins #52 对应包。
- 历史已拆出的真实子单仍留在库里，新单不再产生。
