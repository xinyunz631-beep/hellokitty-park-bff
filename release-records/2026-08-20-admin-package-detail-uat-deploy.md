# 管理端套餐伪子单明细 UAT 发布

- 日期：2026-08-20
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `b4f6f4ae`
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `22e62f8`
- Jenkins：[hellokitty-park-uat-deploy #54](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/54/) `SUCCESS`，约 75s
- 勾选模块：`DEPLOY_ADMIN_CONFIG`
- 控制台静态：`/opt/hellokitty-park/static/hkp-admin/releases/39-manual-22e62f8`，上一版 `38-manual-e235075`

## 本次变更

- 订单详情读取 `park_package_fulfillment`，返回 `packageItems[]` 伪子单（二维码、状态、券号）。
- 操作记录和时间线补套餐发券 / 出票失败 / 核销跟踪。
- 控制台商品表下新增「套餐明细」表。主商品仍只一行，伪子项不进 `items[]`。

## 验证证据

- 本地：`packageOrderDetailShouldExposePseudoSubItemsAndTracking`、`orderDetailShouldReadPackagePseudoSubOrdersFromFulfillmentTable` 通过；`admin-config` compile 通过。
- 前端：`tsc --noEmit`、`check:routes`、`max build` 通过。
- Jenkins #54：`GIT_BRANCH=uat`，`DEPLOY_ADMIN_CONFIG=true`。
- Supervisor：`hellokitty-admin-config` RUNNING，健康检查 `UP`。
- 静态：`https://hellokitty-uat.yoursite.xin/admin/` 200，`umi.506d789b.js`。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 后端：按上一版 `uat` 提交 `fc60366f` 再发 `admin-config`。
- 前端：把 `current` 指回 `releases/38-manual-e235075` 并 `sudo systemctl reload nginx`。
