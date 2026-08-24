# hkp-admin 套餐子项部分退 UAT 发布

- 日期：2026-08-24
- 环境：UAT
- 未发布生产，未把 `uat` 合入 `prod`

## 发布范围

- 后端仓库：`HelloKitty乐园后端项目`，分支 `uat`，提交 `7fd5a505`（此前已发 UAT）
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `9ce2571`
- 前端产物：本地 `yarn build` 后上传 `dist.zip`（SHA-256 `4fd056e9bcca67452e4d30846075623fb3bd6825e4745dd09b34b314dfbe2a52`）
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/41-manual-9ce2571`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `41-manual-9ce2571`
- 上一版：`40-manual-a81f45f`
- 主资源：`umi.1af896cd.js` / `umi.374babd0.css` / `p__order__index.2b0be43b.async.js`

## 本次变更

- 套餐订单详情商品表只展示 `packageItems[]` 子项，金额和售后走后端字段，不再写死 `-`。
- 人工退款弹窗按子项 `lineNo`/`itemNo` 勾选，建议金额不超过剩余实付。
- 未操作后端 Jenkins，本轮只发控制台静态。

## 验证

- 本地：`tsc --noEmit`、`check:routes`、`max build` 通过
- `https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，index 与本地 `dist/index.html` SHA 一致
- `umi.1af896cd.js`、`p__order__index.2b0be43b.async.js` HTTP 200
- 服务器 `nginx -t` 通过并已 reload

## 回滚

```bash
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/40-manual-a81f45f /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
