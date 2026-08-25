# 家庭套餐餐饮明细和 POS 券明细 UAT 发布

- 日期：2026-08-25
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor / 静态切包发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `beb370ff`
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `8adc95f`
- 模块：`admin-config`、`order`、`bff`、`hkp-admin`

## 本次变更

- 家庭套餐餐饮子项按最终结构写入分类明细：饮品 / 主食 / 小食 / 甜品 / 赠品。
- 两个 POS 兑换券（`20100073929` 餐饮、`11406073736` 旅拍）同步券明细。
- 小程序菜单 / 商品 / 订单子项回传 `includes` 与 `itemDetails`。
- 管理端已发布套餐构成按分类展示餐饮明细和券明细。

## 产物

- admin-config jar SHA-256：`197cc68b40298e1d61c8847cb4d8f944e4896ad106089cb61f38e5b4aae6a335`
- order jar SHA-256：`34df4e5b1a29fbe4ff30f6d5bf4b08ac3bcbdbd8f0489a11f0f217b9dbb394a9`
- bff jar SHA-256：`87309247eea2333d179804789bb0fee165f437a05d6f9d4e3cbe9567c9009218`
- 前端 `dist.zip` SHA-256：`c153956dbfb8a7d17c4abec471edc98aaa9cb19a618f2fea41653b2fdb2375de`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/46-manual-8adc95f`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `46-manual-8adc95f`
- 上一版：`45-manual-f296d95`
- 主资源：`umi.5d6bff05.js`
- 打包说明：UAT 运行 Java 21，三个 jar 均用 `-Djava.version=21`，class major=65

## 验证证据

- Supervisor：`hellokitty-admin-config` / `hellokitty-order` / `hellokitty-bff` / `hellokitty-menu` 均为 `RUNNING`。
- 本机健康检查 `admin-config:8086` / `order:8082` / `bff:8081` 均为 `UP`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，主资源 `umi.5d6bff05.js`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status`：`status=UP`。
- Flyway：`flyway_schema_history_admin_config` 已记录 `121`，success=true。
- 目录：餐饮 `itemDetails` 5 组，旅拍券明细 1 组。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260825-1613-d646e911 \
  /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
sudo cp -p /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar.bak.20260825-1710-c88fa602 \
  /opt/hellokitty-park/apps/order/hellokitty-park-order-service.jar
sudo cp -p /opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar.bak.20260825-1710-c88fa602 \
  /opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar
sudo supervisorctl restart hellokitty-admin-config hellokitty-order hellokitty-bff
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/45-manual-f296d95 /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
