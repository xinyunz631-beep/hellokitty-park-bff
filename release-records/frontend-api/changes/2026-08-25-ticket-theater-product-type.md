# 票务商品类型新增 theater（剧场）

## 背景
家庭套餐见面会/剧场赠品改为本地快速通子项码核销后，后台需要独立「剧场」商品类型用于建品与订单筛选统计。见面会继续用 `mascot`，快速通继续用 `fastPass`。

## 后端变更
- `productType` / `categorySection` 新增枚举值：`theater`
- 剧场商品履约默认：`LOCAL_FAST_PASS_VOUCHER`（与快速通、见面会同通道，APK 扫码核销）
- 订单列表 `productType=theater|mascot|fastPass` 可筛到套餐子项本地快速通履约

## 前端需改（hkp-admin）
1. `TicketProductType` 联合类型增加 `'theater'`
2. `TICKET_PRODUCT_TYPE_LABELS` 增加：`theater: '剧场'`
3. `TicketCategorySection`（如有独立枚举）增加 `'theater'`，标签「剧场」
4. 票务商品表单：`theater` 与 `mascot`/`fastPass` 一样走本地快速通履约（`isLocalVoucherProductType` 包含 theater）
5. 订单列表票务类型下拉增加「剧场」

## 发布说明
- 先发 `admin-config`（含 V124）与 `order`
- 管理端前端可随后补 `theater` 文案；未上前端前，接口已接受 `theater`，下拉暂无「见面会/快速通」仍可筛套餐本地码相关订单（fastPass 已扩大）
