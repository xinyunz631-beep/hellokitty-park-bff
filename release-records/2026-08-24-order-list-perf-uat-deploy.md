# 订单列表瘦身与索引 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `282c93fb`
- Jenkins：[hellokitty-park-uat-deploy #65](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/65/) `SUCCESS`，约 179s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_BFF`、`DEPLOY_ADMIN_CONFIG`

## 本次变更

- 小程序订单列表不再返回套餐票码 `qrImage`/`codeImage`/`ticketVouchers`/`notice`。
- 详情和套餐子项详情仍带码。
- admin-config V118 补齐 `park_order` 用户/时间/手机/会员号等列表索引。

## 产物

- order jar SHA-256：`0357f0ce7bc8ae0d00a0fcbffef8f8636b940905d658776c3ecdc6c9df9ba482`
- bff jar SHA-256：`50088ca1af3c07cdd7d7bade92a768966891aeac6c2bb014850c7f5396e490c7`
- admin-config jar SHA-256：`5464ae3a1a577f9c69279c7238d0bc445ab6a16af6a50c6f3d7047685e7daf7d`
- 产物时间：2026-08-24 18:06～18:08

## 验证证据

- Jenkins #65 `SUCCESS`，supervisor `hellokitty-order` / `hellokitty-bff` / `hellokitty-admin-config` 均为 `RUNNING`，健康检查 `UP`。
- Flyway `V118__optimize_order_list_indexes.sql` 已成功；`idx_park_order_user_scene_created` 等 9 个新索引已存在。
- 按 `user_id` 取最近 10 单：从全表扫约 144ms 降到索引约 3ms。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `a60de1a1` 后重新发布 `order` + `bff` + `admin-config`。索引可用 `DROP INDEX IF EXISTS` 按需回退。
