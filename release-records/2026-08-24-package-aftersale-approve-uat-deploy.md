# 套餐部分退审核打款 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `8d3c4a8f`
- Jenkins：[hellokitty-park-uat-deploy #64](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/64/) `SUCCESS`，约 127s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_ADMIN_CONFIG`

## 本次变更

- 审核打款允许所选套餐子项已是 `REFUNDING`，通过后标 `REFUNDED`。
- 新申请仍拒绝已在退或已退的子项。
- 审核失败解开熔断包装，把订单中文原因回给控制台。

## 产物

- order jar SHA-256：`3ce9ce848b637dd638152af674884413fe0b8c22c51851ff770f20be2a10f11e`
- admin-config jar SHA-256：`55a66722b1be386bf38f541dbbce8b2e0ad358f1538dd69ad7e440e2d6eab03b`
- 产物时间：2026-08-24 17:40

## 验证证据

- Jenkins #64 工作区从 `4103d91` 重置到 `8d3c4a8`，`BUILD SUCCESS` 后重启 `admin-config`、`order`。
- Supervisor：`hellokitty-order` / `hellokitty-admin-config` 均为 `RUNNING`，健康检查 `UP`。
- 现网 order jar 含 `allowPendingRefund`；admin-config jar 含 `unwrapFeign`。
- 售后 `RF20260824165749371S7222K` 仍待审核，可在控制台再点审核通过验证打款。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `4103d912` 后重新发布 `order` + `admin-config`。
