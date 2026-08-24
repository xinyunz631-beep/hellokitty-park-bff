# 套餐子项状态文案 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `4103d912`
- 同次包一并带上 `fb6b8332`（套餐 SKU 名与标题相同时不再叠字）
- Jenkins：[hellokitty-park-uat-deploy #63](https://hellokitty-uat.yoursite.xin/jenkins/job/hellokitty-park-uat-deploy/63/) `SUCCESS`，约 131s
- 勾选模块：`DEPLOY_ORDER`、`DEPLOY_ADMIN_CONFIG`
- 未发 BFF：`statusText` 由 order 生成，BFF 透传

## 本次变更

- 套餐子项未用文案：门票 `待入园`，券 / 快速通 / 餐饮 / 旅拍 `待使用`。
- 已用：门票 `已入园`，其它 `已使用`。退款中 / 已退款不变。
- 只改 `statusText`，不改 `status` 枚举和履约逻辑。

## 产物

- order jar SHA-256：`5aa9e6be97a252160a1d575c0ea991d161e0ded4d5088a8158f429f95363260b`
- admin-config jar SHA-256：`e8b1dc722859dd06f71db6ec49704294fb4c3de0ec32bab3b7fdadef40836cc2`
- 产物时间：2026-08-24 17:20

## 验证证据

- Jenkins #63 工作区从 `7fd5a50` 重置到 `4103d91`，`BUILD SUCCESS` 后重启 `admin-config`、`order`。
- Supervisor：`hellokitty-order` / `hellokitty-admin-config` 均为 `RUNNING`，健康检查 `UP`。
- 机内 `GET /api/order/orders/TKT20260824144521079S7222C`：门票 `UNUSED/待入园`，其余 6 项 `UNUSED/待使用`。
- 机内 `GET /api/order/orders/TKT20260824165446667S72223`：未用门票仍 `待入园`，退款中子项仍 `退款中`。
- 现网 jar 含 `待入园`/`待使用`，order 侧已无套餐「未核销」文案。
- 未操作 `prod` 分支，未触发生产 Jenkins。

## 回滚

- 将 `uat` 回退到 `7fd5a505` 后重新发布 `order` + `admin-config`。
