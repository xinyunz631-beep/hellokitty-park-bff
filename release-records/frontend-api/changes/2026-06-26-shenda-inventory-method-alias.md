# 深大库存同步 METHOD 修正

- 日期：2026-06-26
- 影响端：调度任务、后端管理平台运维入口
- 变更类型：三方 METHOD 映射、库存同步配置
- 涉及接口：`POST /api/xxl-job/shenda/mall-inventory/sync`

## 变更说明

- 商城库存同步默认 METHOD 从旧内部名 `MALL_GOODS_STOCK_QUERY` 改为申达真实 METHOD `getStorageCountInfo`。
- 兼容旧手工参数：继续传 `methodName=MALL_GOODS_STOCK_QUERY` 时，后端会映射为 `getStorageCountInfo`，不再向申达发送不存在的方法名。
- 申达 `getStorageCountInfo` 会携带 `v_sStorageCode`，默认取 `shenda.inventory-sync.storage-code`。
- 酒店房态同步默认从旧内部名 `HOTEL_ROOM_STOCK_QUERY` 改为 `disabled`。当前申达基础资料未提供对应真实 METHOD，避免继续调用不存在的方法名。
- 申达响应解析补充支持大写 `DATA` 嵌套结构，并在 `SUCCESS=False` 或 `v_sRet=False` 时返回明确后端错误。
- 若使用按商品编码查询类 METHOD，后端会从已归档的 `admin_shenda_goods_master.goods_code` 取商品编码，不再依赖一次性批量拉取接口重复返回。

## 配置项

```yaml
shenda:
  inventory-sync:
    mall-method-name: getStorageCountInfo
    hotel-method-name: disabled
    storage-code: 001041
    location-code: 001045
    goods-code-limit: 500
```

## 验证建议

```text
POST /api/xxl-job/shenda/mall-inventory/sync
POST /api/xxl-job/shenda/mall-inventory/sync?methodName=MALL_GOODS_STOCK_QUERY
POST /api/xxl-job/shenda/mall-inventory/sync?methodName=mall=getStorageCountInfo,storage=001041,hotel=disabled
```

预期不再出现深大返回“没有找到METHOD方法名MALL_GOODS_STOCK_QUERY/HOTEL_ROOM_STOCK_QUERY”。
