# hkp-admin 套餐子项明细表单 UAT 发布

- 日期：2026-08-25
- 环境：UAT
- 未发布生产静态；`uat` 已合入 `prod` 并 push

## 发布范围

- 前端仓库：`hkp-admin`，分支 `uat`，提交 `645a780`
- UAT Jenkins `hkp-admin-uat-deploy` 返回 502，本轮本地 `yarn build` + scp 切包
- 产物 `dist.zip` SHA-256：`5cd86790b699054e809b452d773b1d87ab23f4de26e7fcaf0e9d849139287927`
- 发布目录：`/opt/hellokitty-park/static/hkp-admin/releases/47-manual-645a780`
- 当前软链：`/opt/hellokitty-park/static/hkp-admin/current` → `47-manual-645a780`
- 上一版：`46-manual-8adc95f`
- 主资源：`umi.884f4c2b.js` / `7147.8a203f44.async.js`

## 本次变更

- 新建/编辑跨业态套餐时，子项可维护分类明细（饮品/主食/小食/甜品/赠品、券明细、套餐子项明细）。
- 保存后回写 `itemDetails` 与 `includes`。

## 验证

- `https://hellokitty-uat.yoursite.xin/admin/` HTTP 200，index 含 `umi.884f4c2b.js`
- `umi.884f4c2b.js`、`7147.8a203f44.async.js`、`/admin/trade/ticket/create` HTTP 200
- `prod` 已推送 `4f2b35e`（merge uat）

## 回滚

```bash
sudo ln -sfn /opt/hellokitty-park/static/hkp-admin/releases/46-manual-8adc95f /opt/hellokitty-park/static/hkp-admin/current
sudo nginx -t && sudo systemctl reload nginx
```
