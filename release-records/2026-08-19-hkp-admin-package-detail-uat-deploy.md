# hkp-admin 套餐详情与入园核验枚举 UAT 发布

- 日期：2026-08-19
- 环境：UAT
- 未发布生产静态资源

## 发布范围

- 前端仓库：`hkp-admin`，分支 `uat`，提交 `e235075`
- 变更：已发布套餐详情分层展示；入园核验 `ID_CARD` / `QR_CODE` 显示为身份证 / 票码
- 前端产物：本地 `yarn build` 后上传 `dist.zip`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/38-manual-e235075`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `38-manual-e235075`
- 主资源：`umi.5992de16.js` / `umi.374babd0.css`
- dist SHA-256：`bc4649224c78329db8849228a0d69384cf7ac44174225027628a5343b16f7457`

## 验证

- `https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，index 指向 `umi.5992de16.js`
- `umi.5992de16.js`、`umi.374babd0.css`、`p__ticket__products.50835be2.async.js` HTTP 200
- 服务器 `nginx -t` 通过并已 reload

## 回滚

```bash
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/37-manual-5482442 /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
