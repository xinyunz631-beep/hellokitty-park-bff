# 智游宝短链同商品多张入园码拆分

## 问题

标准门票同商品购买多张时，短链页 `searchData.result` 返回多张入园码，但第三方解析只取 `result[0]`，订单详情两张履约共用同一 `assistCheckNo` / 二维码图。

## 修复

| 模块 | 内容 |
| --- | --- |
| thirdparty | `ZhiyoubaoShortLinkCodeImageService` 遍历 `searchData.result` 全量拉码，按 `assistCheckNo` 去重 |
| order | 同行多履约按履约下标一对一取码；缓存码数不足时强制补拉；按 `assistCheckNo` 防重复出码 |

## 发布提示

- 待发布模块：`thirdparty`、`order`
- 历史订单打开详情时会自动补拉并写回 `voucher_payload.shortLinkCodes`
