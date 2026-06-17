# 管理端会员和商城 P0 契约补齐

## 背景

- `hkp-admin` 最新接口仓库要求会员补录、会员门店、权益发放和商城配置继续去 mock 化。
- 后端缺口集中在管理端接口契约：会员门店仍返回数组、会员 lookup 缺目标补录字段、权益发放不接收 FormData、商城新增时部分业务编码仍必填、赠品规则缺状态变更接口。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/members/profiles/lookup` | 响应补 `canCreate/suggestedAction/targetMemberNo/targetPhone/targetJoinStoreId/targetJoinStoreName/targetCards` 等目标会员字段 |
| `POST /api/admin-config/members/profiles` | 请求补 `supplementMode/targetMemberNo/openCard/cardSchemeId/cardSchemeName/cardType/autoGenerateCardNo`；重复会员在 `supplementMode=supplementCard` 时可走补主卡 |
| `GET /api/admin-config/members/stores` | 响应从 `StoreOption[]` 改为 `PageResult<StoreOption>`，支持 `scene/status/memberSchemeId/page/current/size/pageSize` |
| `POST /api/admin-config/members/benefits/{id}/grant` | 同一路径兼容 `application/json` 和 `multipart/form-data`，可接前端上传名单文件和发放备注字段 |
| `POST /api/admin-config/mall/products` | `productCode` 可省略，后端按 `spuId` 或业务流水号生成 |
| `POST /api/admin-config/mall/categories` | `categoryId` 可省略，后端自动生成 |
| `POST /api/admin-config/mall/recommendations` | `poolId` 可省略，后端自动生成 |
| `POST /api/admin-config/mall/gifts` | `giftRuleId` 可省略，后端自动生成 |
| `PATCH /api/admin-config/mall/gifts/{id}/status` | 新增赠品规则发布状态变更接口 |

## 规则

- 会员门店仍只返回真实出现过的门店、仓库或自提点；没有真实数据时返回空分页，不返回 mock 门店。
- `memberSchemeId` 目前作为前端契约兼容参数保留，后端不会伪造按方案绑定的门店关系。
- 会员补卡仅在 lookup 命中已有会员、且提交 `supplementMode=supplementCard` 时触发；目标会员已有主卡会返回业务错误。
- 权益发放 multipart 当前登记批次和文件名，不同步执行名单导入，不伪造成功人数。
- 商城编码自动生成只影响新增；编辑接口仍按路径 `id` 定位原记录。

## 前端动作

- 会员门店下拉需要按分页结构读取 `list`，不要再按裸数组解析。
- 会员补录页可根据 `suggestedAction=create/supplementCard/viewDetail` 决定创建、补卡或跳详情。
- 权益发放页面可以直接提交 `FormData` 到原 grant 路径。
- 商城新增商品、分类、推荐池、赠品规则时可以不传对应业务编码。

## 发布/验证

- 本地 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- 已提交并推送 `98073c9 feat(admin-config): 补齐会员商城P0契约` 到 `uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config` 到 UAT；该 fallback 执行 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web 构建号。
- UAT `hellokitty-admin-config` supervisor 状态 `RUNNING`，本机健康检查 `http://127.0.0.1:8086/actuator/health` 返回 `{"status":"UP"}`。
- UAT OpenAPI `/v3/api-docs` 确认：
  - `GET /api/admin-config/members/stores` 已包含 `keyword/storeType/scene/status/memberSchemeId/page/current/size/pageSize`。
  - `POST /api/admin-config/members/benefits/{id}/grant` 已同时声明 `multipart/form-data` 和 `application/json`。
  - `PATCH /api/admin-config/mall/gifts/{id}/status` 已存在。
- UAT 外网受保护路由验证：
  - `GET https://hellokitty-uat.yoursite.xin/api/admin-config/members/stores?current=1&pageSize=1&scene=join` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`da107a39eb7440dcac41d8a05d62d391`。
  - `PATCH https://hellokitty-uat.yoursite.xin/api/admin-config/mall/gifts/GIFT_TEST/status` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`3178365f35bd4e279711edba92489af0`。
