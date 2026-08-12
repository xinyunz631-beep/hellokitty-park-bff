# 管理端票务核销筛选条件

## 变更

- `GET /api/admin-config/ticket/verifications` 新增 `productType`、`startAt`、`endAt` 查询参数。
- 核销记录按票码实例关联的票务商品类型和 `verify` 操作时间筛选。
- 原有 `keyword/status/page/size` 参数保持兼容。

## 前端影响

- hkp-admin 核销记录页新增“门票类型”和“核销时间”筛选。
- 导出票务核销记录沿用当前页面的门票类型和核销时间条件。

## 验证

- admin-config 定向编译与测试。
- hkp-admin typecheck、路由检查和生产构建。
