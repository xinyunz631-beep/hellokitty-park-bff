# 小程序套餐子项与控制台对齐 UAT 发布

- 日期：2026-08-20
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `8a2ac022`
- Jenkins：[hellokitty-park-uat-deploy #55](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/55/) `SUCCESS`，约 115s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_BFF`

## 本次变更

- 小程序订单接口顶层补 `packageItems[]`，与控制台同一批伪子单。
- `packageDetail.items[]` / `packageDetail.packageItems[]` 同一列表；`items[]` 仍只有主套餐一行。
- 伪子单补齐 `subOrderNo`、`trackText`、`itemTypeText`、出票失败 `FAILED`。
- 本轮不改 `hkp-mp`，发布后由前端解析。

## 产物

- order jar SHA-256：`3eacdd4c6c1bae1301d7870b5d3f0c4747f9e8b277a1c2d562870eaec25984e5`
- bff jar SHA-256：`6f9bf132f8af30f600d4d4002cad9381b38fd0602bd074aa36fa4a287efb1447`

## 验证证据

- 本地：`PackageOrderFulfillmentServiceTest` 3 个用例通过；`BffOrderViewsTest` 3 个用例通过。
- Jenkins #55：`GIT_BRANCH=uat`，`DEPLOY_ORDER=true`，`DEPLOY_BFF=true`。
- Supervisor：`hellokitty-order` / `hellokitty-bff` RUNNING。
- 本机健康检查：order `:8081`、bff `:8080` 均为 `UP`。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 按上一版 `uat` 提交 `ada66687` 再发 `order` + `bff`。
