# hkp-admin 699cb81 管理端实际接口覆盖复核

## 背景

- 复核时间：2026-06-18 16:42 CST
- 前端基线：
  - `hkp-admin@699cb81 docs(coupon): 修正小程序券链路签名口径`
  - 后续校准到 `hkp-admin@ea96765 同步门票真实微信支付契约`
- 后端基线：
  - `/Users/zhangxinyun/Documents/HelloKitty乐园后端项目`
  - `origin/uat@6ecc3be fix(order): 跳过直出票订单支付退款`
  - 后续校准到 `origin/uat@2e44302 fix(pay): 接入微信真实退款`
- 本次只做管理端实际 service 层覆盖复核，不改前端仓库；前端可读结果统一沉淀在后端 `release-records/frontend-api/`。

## 比对范围

1. `hkp-admin/src/services/**/*.ts`
2. `hkp-admin/src/services/request.ts`
3. `hkp-admin/src/mock/admin.ts`
4. `hellokitty-park-admin-config-service` 当前 Controller 和既有 `release-records/frontend-api` 记录

## 复核结论

### 1. 当前 hkp-admin 实际 service 层没有新增后端路由缺口

按 `hkp-admin/src/services/**/*.ts` 实抽，当前共有 190 组唯一的 `METHOD + path` 调用。与后端当前 Controller 方法级路由逐项比对后：

- 已匹配：190
- 未匹配：0

结论是：当前 `hkp-admin@699cb81` 实际 service 层没有新增后端缺接口问题，军令部后端不需要为这轮管理端代码再补新的 Controller 路由。

### 2. 当前仍在使用一批兼容旧路径，但后端已经承接

这批路径不是“后端没实现”，而是前端仍在走兼容层：

| 前端 service | 当前路径 | 后端承接 | 说明 |
| --- | --- | --- | --- |
| 通用工作台/模块记录 | `GET /api/dashboard/overview`、`GET/POST /api/modules/{moduleKey}/records` | `AdminLegacyPlatformController` | 通用工作台和模块记录兼容路径，后端已保留承接 |
| 领域发布状态 | `GET /api/domains/summary`、`GET /api/domains/publish-statuses` | `AdminLegacyPlatformController` | 领域汇总和发布状态兼容路径，后端已保留承接 |
| 通用内容资源 | `GET/POST /api/content/{resourceType}`、`PUT /api/content/{resourceType}/{id}`、`PATCH /api/content/{resourceType}/{id}/status` | `AdminLegacyPlatformController` | 当前 `notice`、`navigation`、`parkGuide` 仍走这组兼容路径 |
| 系统配置 | `GET/POST/PUT /api/system/configs` | `AdminSystemConfigController` | Controller 同时挂了 `/api/admin-config/system/configs` 和 `/api/system/configs` 两组 mapping |

补充：

- `banner` 当前在 `hkp-admin/src/services/content.ts` 已经通过 `admin-config.ts` 包装走真实 `/api/admin-config/cms/resources`，不再依赖通用 `content/{resourceType}` 路径。
- 2026-06-13 的后端记录已经做过这批兼容路径的补齐，因此本轮不应再把它们回退判定为“管理端缺接口”。

### 3. “不要有 mock 数据” 的风险点在前端本地 mock 选择逻辑，不在后端缺路由

当前 `hkp-admin/src/services/request.ts` 仍保留本地 mock 兜底逻辑：

- `/admin-config/auth/**`
- `/admin-config/**`
- `/content/mini-program/**`

这三类路径不会走 `src/mock/admin.ts`。

但对于其他路径，如果当前环境不是生产，且 `hasAdminMockHandler(method, url)` 命中，则仍可能直接返回本地 mock。`src/mock/admin.ts` 里当前还保留了这些 handler：

- `/dashboard/overview`
- `/domains/summary`
- `/domains/publish-statuses`
- `/modules/{moduleKey}/records`
- `/content/(banner|notice|navigation|parkGuide)`

因此：

- 当前 `system-config.ts` 虽然仍走旧别名 `/api/system/configs`，但后端真实承接存在，也不在 `src/mock/admin.ts` 的命中清单里。
- 真正还存在本地 mock 风险的是仍使用兼容通用路径的页面能力，尤其是：
  - 工作台概览
  - 域发布状态
  - 模块记录
  - `notice`、`navigation`、`parkGuide` 通用内容页

这属于前端本地开发态/验收态风险，不是后端新增路由 gap。

### 4. 后续基线校准到 hkp-admin@ea96765 后，service 层结论不变

`699cb81..ea96765` 之间，`hkp-admin` 当前只新增了 8 个文档提交，且差异仍全部落在 `docs/codex/**`：

- `docs/codex/admin-api-requirements/latest.md`
- `docs/codex/admin-api-requirements/mp-bff-requirements/README.md`
- `docs/codex/admin-api-requirements/mp-bff-requirements/coupon-bff-required-interfaces-2026-06-18.md`
- `docs/codex/admin-api-requirements/mp-bff-requirements/route-api-map.md`
- `docs/codex/admin-api-requirements/ticket-backend-required-interfaces-2026-06-13.md`
- `docs/codex/admin-api-requirements/ticket-center.md`
- `docs/codex/interface-integration.md`

当前 `src/services/**` 没有任何新增或修改，因此：

- 管理端实际 service 层仍是前面这 190 组唯一 `METHOD + path` 调用
- 之前得出的 `190 匹配 / 0 未匹配` 结论保持不变

同时，后端 `6ecc3be..2e44302` 这段提交也没有触到 `hellokitty-park-admin-config-service` 的 Controller、Repository 或 Mapper 读写面；变更集中在票务订单、智游宝回调、支付与退款链路。因此本轮最新 HEAD 校准后，管理端这份“实际 service 层没有新增后端路由缺口”的结论仍然成立。

### 5. 后续建议

#### 对军令部后端

- 当前 `hkp-admin@699cb81` 不需要新增 Controller 路由。
- 兼容路径暂时保留，继续作为老页面和平滑迁移兜底。

#### 对前端攻城狮

- `system-config.ts` 建议切到规范路径 `/api/admin-config/system/configs`，不要继续依赖旧别名。
- 对于 `dashboard/domains/modules/content` 这批兼容通用页：
  - 本地/UAT 验收时显式关闭本地 mock，避免把前端假数据误看成后端已返回真实数据。
  - 能迁到规范 `/api/admin-config/**` 路径的，优先迁到规范域接口，逐步退出通用兼容层。

## 结论归纳

这轮 `hkp-admin@699cb81` 的实际接口覆盖复核，结论不是“后端还缺接口”，而是：

1. 管理端当前 service 层 190 组实际接口全部有后端承接。
2. 剩余风险集中在前端仍使用兼容旧路径，以及本地 mock 逻辑可能覆盖这些旧路径。
3. 后端当前更需要继续处理运行态和业务闭环问题，而不是再补一轮管理端路由。
4. 即使把基线继续校准到 `hkp-admin@ea96765` 和后端 `origin/uat@2e44302`，这份管理端 service 覆盖结论也没有变化。
