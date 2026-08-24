# 套餐部分退详情与审核不整单退 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor 脚本发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `14818990`
- 模块：`order`、`admin-config`

## 本次变更

- 售后列表/详情回填部分退 `itemTitle`、`requestedQuantity`、`packageRefundItems[]`。
- 审核通过读取 `packageRefundItems`，只勾部分套餐子项时保持 `PART_REFUNDED`，不整单作废未选项。

## 产物

- order jar SHA-256：`6fe468e202e9c5956e5657ed0a345d3e3637fc4aaf2aee2fd70d7353fa131b2a`
- admin-config jar SHA-256：`2d6edacc41ce6922a2d5d8862b9994777b3ffb359cd91f072f7300bc7366b2ca`
- 产物时间：2026-08-24 18:45～18:48

## 验证证据

- 现网 jar SHA 与本地打包一致。
- Supervisor：`hellokitty-order` / `hellokitty-admin-config` 均为 `RUNNING`，健康检查 `UP`。
- 现网 order jar 含 `coversAllUnusedItems` / `isPackagePartialSelection`；admin-config jar 含 `enrichAftersalePackageRefundView`。
- 售后 `RF20260824181155489S7222B` 仍待审核，可在控制台再点详情和通过验证。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar.bak.20260824-1846-14818990 \
  /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar
sudo cp -p /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260824-1846-14818990 \
  /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
sudo supervisorctl restart hellokitty-order hellokitty-admin-config
```
