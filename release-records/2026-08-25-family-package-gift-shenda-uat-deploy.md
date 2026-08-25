# 家庭套餐结算价、赠品与深大编码 UAT 发布

- 日期：2026-08-25
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor / 静态切包发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `d646e911`
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `f296d95`
- 模块：`admin-config`、`order`、`bff`、`menu`、`hkp-admin`

## 本次变更

- 家庭套餐 `HKP-PKG-FAMILY-1088` 付费子项结算价改为 390 / 400 / 298，赠品结算 0 且不可退。
- 维护深大商品 `20100073929`（餐饮）、`11406073736`（旅拍），渠道仅 `offline`，不进小程序商城。
- 餐饮券、旅拍券绑定上述商品编码；POS 核销上报优先用券模板深大编码。
- 购票菜单 / 订单详情透出 `gift`、`giftText`、结算价；管理端套餐构成展示「赠送不退」，退款勾选置灰。

## 产物

- admin-config jar SHA-256：`ac910cdf762ad6244e88283bc432358f3886d7e2948332a4509f911625ccb6e2`
- order jar SHA-256：`b2dd53f7e22e70c5e29232c479bcd6fb264f2b76de7832a419cd1ceac8baa861`
- bff jar SHA-256：`f3397e3cf66d115334b2e3b9f6225d72804201d152ce5192376d63f4e44c83d7`
- menu jar SHA-256：`8285b312688bfc61483c3f968dc775b463decef1080a4e02e71a60b5d9930786`
- 前端 `dist.zip` SHA-256：`5fe113408dbc72cdc6925804d3c410822f3e55bfc52dce06ac64f00ec2a0ea4d`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/45-manual-f296d95`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `45-manual-f296d95`
- 上一版：`44-manual-0792877`
- 主资源：`umi.261af271.js` / `umi.374babd0.css` / `p__ticket__products.50835be2.async.js` / `p__order__index.516b0eba.async.js`
- 打包说明：UAT 运行 Java 21，四个 jar 均用 `-Djava.version=21` 重打，class major=65

## 验证证据

- Supervisor：`hellokitty-admin-config` / `hellokitty-order` / `hellokitty-bff` / `hellokitty-menu` 均为 `RUNNING`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，主资源 `umi.261af271.js`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status`：`status=UP`。
- Flyway：`flyway_schema_history_admin_config` 已记录 `119`、`120`。
- 目录：餐饮 390 / 门票 400 / 旅拍 298，后四项 `gift=true` 结算 0；关联商品 `20100073929`、`11406073736`。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260825-1613-d646e911 \
  /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
sudo cp -p /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar.bak.20260825-1613-d646e911 \
  /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar
sudo cp -p /opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar.bak.20260825-1613-d646e911 \
  /opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar
sudo cp -p /opt/hellokitty-park/apps/menu/hellokitty-park-menu-service.jar.bak.20260825-1613-d646e911 \
  /opt/hellokitty-park/apps/menu/hellokitty-park-menu-service.jar
sudo supervisorctl restart hellokitty-admin-config hellokitty-order hellokitty-bff hellokitty-menu
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/44-manual-0792877 /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
