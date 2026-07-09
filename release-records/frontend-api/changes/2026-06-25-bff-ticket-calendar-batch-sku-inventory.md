# 小程序票务批量日历补 SKU 级库存价格

## 基本信息

- 日期：2026-06-25
- 分支：uat
- 影响端：小程序、hkp-mp
- 变更类型：向后兼容字段新增 / 响应明细补齐 / 无新增路径
- 契约来源：`hkp-admin@origin/feature/ticket-annual-card-closure` 的 `docs/codex/admin-api-requirements/mp-bff-requirements/ticket-booking-sku-calendar-batch-required-interfaces-2026-06-25.md`
- 说明：该契约文件尚未进入约定匹配源 `hkp-admin@feature/admin-business-platform:docs/codex`，本次按用户截图指定文件补齐后端缺口。

## 变更摘要

`POST /api/bff/tickets/products/calendar-batch` 和内部 `POST /api/admin-config/mini-program/tickets/products/calendar-batch` 新增可选请求字段 `includeSkuInventory`。

- 不传或传非 `true`：保持原商品日期摘要响应，仍返回 `minPriceCent/availableStock/saleStatus/restrictionReason`。
- 传 `true`：在 `calendars[].days[]` 下新增 `skuInventories[]`，返回每个 SKU 在当天的价格、库存和售卖状态。

该字段用于解决多票种商品中“非最低价 SKU 当天价格被后台改动后，小程序首屏只看商品最低价摘要导致展示不准”的问题。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/tickets/products/calendar-batch` | 只返回商品日期级摘要 | 可选 `includeSkuInventory=true` 后返回 SKU 级 `skuInventories[]`，旧摘要字段不变 | 小程序批量日历请求传 `includeSkuInventory: true`，用 `days[].skuInventories[]` 构建票种当天价量，删除多票种商品额外调用单商品 `/calendar` 的临时补查 |
| POST | `/api/admin-config/mini-program/tickets/products/calendar-batch` | 内部接口只返回商品日期级摘要 | 内部 DTO 同步支持 `includeSkuInventory` 和 `skuInventories[]` | 前端无直接调用；BFF 透传使用 |

## 请求变化

- 新增字段：
  - `includeSkuInventory`：`boolean`，非必填；仅 `true` 时返回 SKU 级库存日历。
- 保持字段：
  - `channel`
  - `productCodes[]`
  - `startDate`
  - `endDate`
  - `visitDate`
- 必填变化：无。
- Header/鉴权变化：
  - BFF 路径仍为登录态接口，必须携带 `Authorization: Bearer <accessToken>`。
  - 该接口仍按只读批量查询处理，不要求 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。

## 响应变化

- 保持字段：
  - `traceId`
  - `calendars[].productCode`
  - `calendars[].status`
  - `calendars[].message`
  - `calendars[].days[].date`
  - `calendars[].days[].minPriceCent`
  - `calendars[].days[].availableStock`
  - `calendars[].days[].saleStatus`
  - `calendars[].days[].restrictionReason`
- 新增字段：
  - `calendars[].days[].skuInventories[]`
  - `skuInventories[].skuId`
  - `skuInventories[].variantCode`
  - `skuInventories[].priceCent`
  - `skuInventories[].totalStock`
  - `skuInventories[].soldStock`
  - `skuInventories[].lockedStock`
  - `skuInventories[].availableStock`
  - `skuInventories[].publishStatus`
  - `skuInventories[].saleStatus`
  - `skuInventories[].restrictionReason`
  - `skuInventories[].timeSlot`
- 删除字段：无。
- 错误码变化：无。

### includeSkuInventory=false 或不传

```json
{
  "traceId": "ticket-calendar-batch-local",
  "calendars": [
    {
      "productCode": "TICKET_001",
      "status": "SUCCESS",
      "message": "",
      "days": [
        {
          "date": "2026-06-21",
          "minPriceCent": 6800,
          "availableStock": 100,
          "saleStatus": "ON_SALE",
          "restrictionReason": ""
        }
      ]
    }
  ]
}
```

### includeSkuInventory=true

```json
{
  "traceId": "ticket-calendar-batch-local",
  "calendars": [
    {
      "productCode": "TICKET_001",
      "status": "SUCCESS",
      "message": "",
      "days": [
        {
          "date": "2026-06-21",
          "minPriceCent": 6800,
          "availableStock": 100,
          "saleStatus": "ON_SALE",
          "restrictionReason": "",
          "skuInventories": [
            {
              "skuId": "adult",
              "variantCode": "adult",
              "priceCent": 6800,
              "totalStock": 100,
              "soldStock": 0,
              "lockedStock": 0,
              "availableStock": 100,
              "publishStatus": "published",
              "saleStatus": "onSale",
              "restrictionReason": null,
              "timeSlot": null
            },
            {
              "skuId": "child",
              "variantCode": "child",
              "priceCent": 5800,
              "totalStock": 0,
              "soldStock": 0,
              "lockedStock": 0,
              "availableStock": 0,
              "publishStatus": "published",
              "saleStatus": "onSale",
              "restrictionReason": null,
              "timeSlot": null
            }
          ]
        }
      ]
    }
  ]
}
```

## 后端实现路径

- Controller：`hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/controller/ticket/BffTicketController.java`
- BFF Request/Response DTO：`hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/ticket/BffTicketRecords.java`
- 内部 Controller：`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/controller/InternalMiniProgramTicketController.java`
- 内部 Request DTO：`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/dto/ticket/TicketCalendarBatchRequest.java`
- 内部 Response DTO：`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/dto/ticket/TicketCalendarBatchResponse.java`
- Service：`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/service/TicketAdminService.java`
- Repository/Mapper：`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/repository/TicketAdminRepository.java`、`hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/mapper/TicketAdminMapper.java`

## 前端影响

- 小程序可把 `calendar-batch` 请求切为 `includeSkuInventory: true`。
- 多 SKU 商品首屏价格应优先读取对应票种的 `skuInventories[].priceCent`，不要再用商品级 `minPriceCent` 覆盖所有票种。
- 多 SKU 商品不再需要额外补查 `GET /api/bff/tickets/products/{productCode}/calendar`；`quote/confirm` 仍是最终价格和库存事实源。

## 验证记录

- 环境：本地
- 请求数证据：
  - `TicketAdminRepositoryTest.calendarBatchShouldAggregateProductsWithoutLoopingSingleCalendarQuery` 覆盖 2 个商品、同一次 `findInventoryRowsByProductCodes` 批量查询，并验证未调用旧单商品 `findInventoryRows`。
  - Repository 实现按 `productCodes + startDate/endDate` 一次查商品、一次查库存；1、5、20 个商品不会在 BFF 层按商品循环调用旧 `/calendar`。
- 命令：
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am -Dcode.quality.skip=true -Dtest=TicketAdminRepositoryTest,BffTicketControllerTest,InternalMiniProgramTicketControllerTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am -Dcode.quality.skip=true -DskipTests clean package`
- 结果：
  - 通过。覆盖 BFF `includeSkuInventory` 透传、admin-config 批量聚合、SKU 明细返回、每日售卖窗口过滤和模块打包。
- 提交：
  - 已提交 `a35ed7d` 并合并到 `prod@2a96d89`。
- UAT：
  - 本次按规则只提交 `uat` 并合并 `prod`，不触发 Jenkins 发布；UAT traceId 和真实多 SKU 非最低价改价响应片段待发布后补充。
