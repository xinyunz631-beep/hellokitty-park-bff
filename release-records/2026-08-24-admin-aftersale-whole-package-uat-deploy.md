# 小程序整单退售后详情回填套餐子项 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor 脚本发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `80615ae2`
- 模块：`order`、`admin-config`

## 本次变更

- 小程序整单退（无子项清单）售后详情按套餐履约回填 `itemTitle`、`requestedQuantity`、`refundScope=WHOLE` 和展示用 `packageRefundItems[]`。
- `progress` 为空时补「提交退款申请」。
- 整单申请仍不持久化 `packageRefundItems`，避免审核误走部分退。

## 产物

- order jar SHA-256：`54163ba4666d42e9a1327c1039de074f1427b4bb3437e810bd1f82b85c8b7bed`
- admin-config jar SHA-256：`cde77fc36ad90b3b1df383e8395970e6b22baf8f7bc619185b7d6163a8f4f47e`
- 产物时间：2026-08-24 19:03～19:06

## 验证证据

- 现网 jar SHA 与本地打包一致。
- Supervisor：`hellokitty-order` / `hellokitty-admin-config` 均为 `RUNNING`，健康检查 `UP`。
- 现网 order jar 含 `appendPackageRefundDisplay` / `ensureRefundApplyProgress`；admin-config jar 含 `ensureAftersaleProgress` / `packageRefundViewItem`。
- 售后列表未登录返回 `401 ADMIN_AUTH_TOKEN_MISSING`，鉴权未放开。
- 可在控制台再点 `RF20260824182520220S7222J` 详情，申请商品应能看到整单套餐子项。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar.bak.20260824-1904-80615ae2 \
  /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar
sudo cp -p /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260824-1904-80615ae2 \
  /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
sudo supervisorctl restart hellokitty-order hellokitty-admin-config
```
