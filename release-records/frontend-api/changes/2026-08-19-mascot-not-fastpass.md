# 管理端选见面会不再落到快速通

## 背景

运营在票务商品编辑里把商品类型改成「见面会」后，小程序分区会跳回「快速通」，保存后 `classifyName` 仍是「快速通」，小程序 Tab 也还是快速通。

根因有两处：

1. 管理端表单 `onValuesChange` 在回写分区时用了过期的 `productType`，把刚选的见面会分区又改成 fastPass。
2. 后端保存时未按 `productType=mascot` 强制分区，并会保留旧的种子分类名「快速通」。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST/PUT | `/api/admin-config/ticket/products**` | 见面会可带着 fastPass 分区和「快速通」分类名落库 | `productType=mascot` 强制 `categorySection=mascot`；种子分类名「快速通」改为「见面会」 | 选见面会后分区应保持见面会；保存后再打开应仍是见面会 |
| GET | `/api/bff/tickets/products` | 若库里分区仍是 fastPass，商品进快速通 Tab | 保存后分区/分类名对齐，进见面会 Tab | 无需改小程序 |

## 前端影响

- `hkp-admin` 票务商品表单只在 `productType` 变化时同步本地券分区，避免选见面会后被快速通覆盖。
- `hkp-mp` 不改代码。发布管理端和 `admin-config` 后，把见面会商品再保存一次即可。

## 验证

- `hellokitty-park-admin-config-service` 主代码编译通过
- 新增 `upsertProductShouldAlignMascotSectionAndReplaceStaleFastPassClassifyName`
