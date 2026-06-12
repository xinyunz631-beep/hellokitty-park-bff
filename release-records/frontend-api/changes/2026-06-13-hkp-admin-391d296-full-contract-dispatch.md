# hkp-admin 391d296 全量接口缺口派单

- 日期：2026-06-13
- 前端提交：`391d296 docs: 补充票务与会员接口缺口`
- 影响端：后端管理平台、小程序、三方对接、管理后台前端
- 类型：前端契约全量比对、无 mock 兜底派单
- 本记录只做协调派单，不代表后端接口已经完成。

## 比对口径

本次只读比对 `hkp-admin/src/services/*.ts` 的全部 `request({...})` 调用，并与后端 Controller 路径做方法和路径比对。路径变量按通配处理，Spring 多路径 Mapping 已展开，避免把 `{id}` 与 `{accountNo}` 这类变量名差异误判为缺口。

前端请求基准：

- 前端仓库：`/Users/zhangxinyun/Downloads/代码/hkp-admin`
- 分支：`feature/admin-business-platform`
- HEAD：`391d296`
- 抽取唯一接口数：`217`

后端请求基准：

- 后端仓库：`/Users/zhangxinyun/Documents/HelloKitty乐园后端项目`
- 分支：`uat`
- HEAD：`29ed145`
- 抽取唯一 Controller 路径数：`366`

当前仓库状态：

- 前端仅有未跟踪 `.idea/`，本次未触碰。
- 后端仅有既有未跟踪 `hellokitty-park-thirdparty-service/src/main/resources/db/migration/V2__comment_thirdparty_api_call_log.sql`，本次未纳入。

## 路径级缺口

后端当前未发现对应 Controller 的管理端真实路径共 6 个：

| 领域 | 方法 | 路径 | 前端来源 | 责任 |
| --- | --- | --- | --- | --- |
| 商城 | POST | `/api/admin-config/mall/products/{id}/publish-check` | `src/services/mall.ts:70` | 军令部后端 |
| 商城 | GET | `/api/admin-config/mall/categories/tree` | `src/services/mall.ts:87` | 军令部后端 |
| 商城 | GET | `/api/admin-config/mall/delivery/options` | `src/services/mall.ts:168` | 军令部后端、外交部视配送候选来源配合 |
| 商城 | GET | `/api/admin-config/mall/rule-conflicts` | `src/services/mall.ts:176` | 军令部后端 |
| 票务 | GET | `/api/admin-config/ticket/verifications` | `src/services/ticket.ts:189` | 军令部后端、账政司 |
| 票务 | POST | `/api/admin-config/ticket/verifications/manual` | `src/services/ticket.ts:199` | 军令部后端、账政司 |

## 全版本去 mock 缺口

以下 12 个接口当前不是 `/admin-config/**` 或 `/content/mini-program/**` 强制真实路径，仍存在被本地 mock/fallback 命中的风险。全版本验收要求不能用 mock 数据假闭环。

| 领域 | 方法 | 路径 | 前端来源 | 处理要求 |
| --- | --- | --- | --- | --- |
| 内容 | GET | `/api/content/{resourceType}` | `src/services/content.ts:24` | 后端补真实接口或前端切到现有真实 CMS 路径 |
| 内容 | POST | `/api/content/{resourceType}` | `src/services/content.ts:37` | 后端补真实接口或前端切到现有真实 CMS 路径 |
| 内容 | PUT | `/api/content/{resourceType}/{id}` | `src/services/content.ts:50` | 后端补真实接口或前端切到现有真实 CMS 路径 |
| 内容 | PATCH | `/api/content/{resourceType}/{id}/status` | `src/services/content.ts:63` | 后端补真实接口或前端切到现有真实 CMS 路径 |
| 领域摘要 | GET | `/api/domains/summary` | `src/services/domain.ts:7` | 后端补真实接口或前端下线 mock 入口 |
| 发布状态 | GET | `/api/domains/publish-statuses` | `src/services/domain.ts:15` | 后端补真实接口或前端下线 mock 入口 |
| 工作台 | GET | `/api/dashboard/overview` | `src/services/modules.ts:8` | 后端补真实接口或前端下线 mock 入口 |
| 模块记录 | GET | `/api/modules/{moduleKey}/records` | `src/services/modules.ts:16` | 后端补真实接口或前端下线 mock 入口 |
| 模块记录 | POST | `/api/modules/{moduleKey}/records` | `src/services/modules.ts:25` | 后端补真实接口或前端下线 mock 入口 |
| 系统配置 | GET | `/api/system/configs` | `src/services/system-config.ts:8` | 前端改为 `/admin-config/system/configs` |
| 系统配置 | POST | `/api/system/configs` | `src/services/system-config.ts:17` | 前端改为 `/admin-config/system/configs` |
| 系统配置 | PUT | `/api/system/configs/{id}` | `src/services/system-config.ts:26` | 前端改为 `/admin-config/system/configs/{id}` |

系统配置后端已存在 `/api/admin-config/system/configs`，见 `changes/2026-06-09-admin-system-config-api.md`。本项优先由前端改路径，后端不应新增裸 `/api/system/configs` 作为长期正式入口。

## 业务闭环缺口

路径存在不等于闭环完成。以下能力需要后端、SQL、三方和测试继续接力：

| 优先级 | 领域 | 缺口 | 责任 |
| --- | --- | --- | --- |
| P0 | 商城 | 管理端发布检查、配送候选、分类树、规则冲突；小程序 `/api/bff/mall/home/categories/products/recommendations/gifts/available/cart/**` | 军令部后端、账政司 |
| P0 | 优惠券 | `coupon-instances` 支持 `activityId/packageNo/orderNo/businessType` 过滤；详情返回活动、券包、订单、核销、退款返还和操作流水；新增券包实例查询；免费领券和小程序领券/K 币/我的券/下单可用券/锁券/核销/退款返还闭环 | 军令部后端、账政司 |
| P0 | 票务 | 原生票务核销流水、人工核销、真实审核流、独立渠道映射；管理后台核销页不能继续借 CRM 券码核验假装票务闭环 | 军令部后端、账政司 |
| P0 | 三方票务 | 票务订单、二维码/票码、使用状态回调、取消和退票只走智游宝，不调用深大；智游宝发码必须传 `callbackUrl` | 外交部三方、军令部后端 |
| P1 | 会员 | 360 详情剩余子表真实聚合；导入预检和 worker；导出文件 worker；变更前后值；黑名单历史台账 | 军令部后端、账政司 |
| P1 | 订单 | 备注历史、非空 tags 存储；导出文件生成 worker 继续保留缺口标识 | 军令部后端、账政司 |

## 角色派单

### 军令部后端

1. 补齐商城 4 个管理端路径和票务 2 个管理端路径。
2. 对 `/dashboard`、`/modules`、`/domains`、非 banner 内容接口给出真实后端路径或实现。
3. 更新 `release-records/frontend-api/changes/` 和主接口文档。
4. 本地至少编译相关模块；新增 SQL 必须走账政司。

### 账政司 SQL

1. 为票务核销流水、商城规则冲突、优惠券实例过滤、券包实例、会员 360 剩余子表、订单备注历史提供表结构或 Mapper 查询支撑。
2. Flyway 迁移必须幂等，关键过滤字段要有索引。
3. 未跟踪 `V2__comment_thirdparty_api_call_log.sql` 不自动纳入，除非本次 SQL 任务明确需要。

### 外交部三方

1. 复核 TICKET 场景不再调用深大。
2. 复核智游宝发码 `callbackUrl`、回调标准化、二维码查询、退票和补偿日志。
3. 三方文档以项目内 `docs/thirdparty/vendor-specs/` 为准。

### 前端攻城狮

1. `src/services/system-config.ts` 切到 `/admin-config/system/configs`。
2. 全版本禁止 `/dashboard`、`/modules`、`/domains`、`/content/**` 继续走 mock 假数据。
3. 后端未补接口时只能展示真实错误或空态，不允许假成功。

### 稽核处测试

1. 验证所有全版本页面不命中本地 mock。
2. 匿名请求受保护接口返回 401，登录态返回 200 或明确业务错误。
3. 票务订单详情 `ticketVouchers` 二维码只来自智游宝；智游宝回调后使用状态落库；TICKET 退款不调用深大。
4. 输出每个接口的 URL、HTTP 状态、业务 code、关键字段和日志标识。

## 当前结论

本次派单完成后，不能再把“前端页面有数据”当成验收标准。全版本验收标准是：请求真实后端、失败真实暴露、数据真实落库、票务只走智游宝、release 记录同步更新。
