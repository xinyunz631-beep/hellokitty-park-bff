# 控制台部分退订单显示部分退款 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`
- Jenkins 已停，本轮用本地打包 + scp + supervisor / 静态切包发布

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `47d46c92`
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `c34926e`
- 模块：`admin-config`、`hkp-admin`

## 本次变更

- 已完成部分退、且没有进行中售后：订单状态返回 `partRefunded`，控制台显示「部分退款」。
- 退款申请中 / 打款中仍显示「退款中」。
- 控制台快捷筛选增加「部分退款」。

## 产物

- admin-config jar SHA-256：`7bad7eb30016a1029ee5e75e03bcfe01dbf646ef6082e9280ef5d5c4162a6ba2`
- 前端 `dist.zip` SHA-256：`a87985121abe76df898768b232d65d5dc4c9ee096e5f5d767c1b0ce01bf48e35`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/43-manual-c34926e`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `43-manual-c34926e`
- 上一版：`42-manual-b26206b`
- 主资源：`umi.e6783146.js` / `umi.374babd0.css` / `p__order__index.fc246e8d.async.js`

## 验证证据

- 现网 admin-config jar SHA 与本地打包一致，mapper 含 `THEN 'partRefunded'`。
- Supervisor：`hellokitty-admin-config` `RUNNING`，健康检查 `UP`。
- `https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，index 主资源为 `umi.e6783146.js`。
- 可刷新 `TKT20260824175222624S7222A`，订单状态应是「部分退款」。
- 未操作 `prod` 分支，未启动 Jenkins。

## 回滚

```bash
sudo cp -p /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260824-1924-47d46c92 \
  /opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
sudo supervisorctl restart hellokitty-admin-config
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/42-manual-b26206b /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
