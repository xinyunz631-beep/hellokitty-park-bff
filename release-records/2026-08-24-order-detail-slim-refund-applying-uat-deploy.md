# 订单详情瘦身与整单退子项状态 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `555fec9e`
- Jenkins：[hellokitty-park-uat-deploy #66](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/66/) `SUCCESS`，约 112s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_BFF`

## 本次变更

- 订单详情 `packageItems` 不再重复带票码图；`ticketVouchers` 相同图只留一份。
- 整单退款申请中，套餐未用子项展示「退款申请中」且不可使用。

## 产物

- order jar SHA-256：`53f7874647b52ac38989b1080de2b66437a287232746bc46f3a459ff945d370f`
- bff jar SHA-256：`22a8bf8ce357d9149c274c20bb554734e87f6ad9169451fd2328ea7aa266068d`
- 产物时间：2026-08-24 18:22～18:23

## 验证证据

- Jenkins #66 `SUCCESS`，supervisor `hellokitty-order` / `hellokitty-bff` 均为 `RUNNING`，健康检查 `UP`。
- 现网 order jar 含 `REFUND_APPLYING`；bff jar 含列表/详情瘦身方法。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `7d486223` 后重新发布 `order` + `bff`。
