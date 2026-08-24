# 套餐子单进入小程序订单列表 UAT 发布

- 日期：2026-08-20
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `d75920fa`
- Jenkins：[hellokitty-park-uat-deploy #52](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/52/) `SUCCESS`，约 69s
- 勾选模块：仅 `DEPLOY_ORDER`

## 本次变更

- 小程序「我的订单」支付拆单后返回餐饮/门票/旅拍等子单，不再只返回套餐主单。
- 未支付、尚未拆出子单的主单仍出现在待付款。
- 主单详情仍可按单号访问。

## 产物

- order jar SHA-256：`2ecf881732a46d3c1548eb1dc6bb0ce38ecc94b9e76fe2966dab3fcf4cd6bd96`
- 运行包含 `ScopedPackageListPredicate`

## 验证证据

- 本地：`OrderLifecycleMapperXmlTest` 5 个用例通过；`order` compile 通过。
- Supervisor：`hellokitty-order` `RUNNING`，本机 `GET http://127.0.0.1:8081/actuator/health` 为 `UP`。
- 启动日志：`Started OrderApplication` 于 `2026-08-20T16:48:17+08:00`。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `e8742db9` 后重新发布 `order`，或按上一版 `uat` 提交再发 Jenkins #51 对应包。
