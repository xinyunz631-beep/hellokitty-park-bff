# 管理端票务商品 categorySection 查询参数

## 背景

- `hkp-admin` 文档和票务页面要求 `GET /api/admin-config/ticket/products` 支持 `categorySection` 查询参数，用于按票务商品分区筛选快速通等商品。
- 后端 service/repository/mapper 已具备 `categorySection` 过滤能力，但 controller 未暴露 query 参数。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/ticket/products` | 新增 query `categorySection?`，与既有 `keyword/publishStatus/productType/channel/page/current/size/pageSize` 一起使用 |

## 规则

- `categorySection` 原样透传到已有票务商品查询逻辑；例如 `categorySection=fastPass` 可筛快速通分区。
- 不改变响应结构，不改变新增、编辑、状态变更和小程序票务 BFF。

## 发布/验证

- 本轮待本地编译、提交、发布 UAT 后回填。
