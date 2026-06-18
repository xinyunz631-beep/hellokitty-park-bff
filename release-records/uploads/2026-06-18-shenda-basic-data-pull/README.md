# 2026-06-18 深大商品基础信息拉取记录

## 本次批量拉取

- 调用时间：2026-06-18 12:20:24 +08:00
- UAT 入口：`POST http://127.0.0.1:8081/api/order/thirdparty/shenda/methods/call`
- METHOD：`getJxcGoodsInfo`
- traceId：`codex-shenda-getJxcGoodsInfo-20260618122024`
- 调用日志表 ID：`74`
- 调用状态：`SUCCESS`
- 深大返回：`v_sRet=True`，`v_sMsg=访问成功`
- 深大剩余提示：`v_sleftcount=195`
- 本次响应实际记录数：`100`

## 已保存文件

- `getJxcGoodsInfo-20260618122024.json`：从 `thirdparty_api_call_log.response_payload` 导出的完整结构化响应。
- `getJxcGoodsInfo-20260618122024.raw.json`：调用日志导出的原始 JSON。
- `getJxcGoodsInfo-20260618122024-codes.tsv`：本次 100 个商品编码清单，字段顺序为 `GOODSCODE GOODSNAME GOODSTYPE FID MODEL SELLPRICE BRAND`。
- `getJxcGoodsInfoByGoodsCode-samples-20260618122024.json`：按商品编码补查样例。
- `getJxcGoodsInfoByGoodsCode-samples-20260618122024.raw.json`：按编码补查原始记录。

## 首尾商品

首条：

```text
GOODSCODE=10702009491
GOODSNAME=KT17-粉色公仔
GOODSTYPE=10702
FID=5023
MODEL=6951260502572
SELLPRICE=325
```

末条：

```text
GOODSCODE=11219009625
GOODSNAME=KT红黑系列蝴蝶结杂物筒
GOODSTYPE=10910
FID=5316
MODEL=
SELLPRICE=165
```

## 按编码补查验证

已使用 `getJxcGoodsInfoByGoodsCode` 补查首尾两个编码，均返回 `v_sRet=True`、`v_sMsg=访问成功`、`DATA` 数量为 `1`。

- `10702009491` traceId：`codex-shenda-getJxcGoodsInfoByGoodsCode-10702009491-20260618122157`
- `11219009625` traceId：`codex-shenda-getJxcGoodsInfoByGoodsCode-11219009625-20260618122157`

## 注意

`getJxcGoodsInfo` 是批量拉取接口，深大侧可能会把已拉取数据标记为已拉取；后续不要重复依赖这个接口补历史数据。若需要回查本次数据，请先用 `getJxcGoodsInfo-20260618122024-codes.tsv` 中记录的 `GOODSCODE`，再调用 `getJxcGoodsInfoByGoodsCode`。
