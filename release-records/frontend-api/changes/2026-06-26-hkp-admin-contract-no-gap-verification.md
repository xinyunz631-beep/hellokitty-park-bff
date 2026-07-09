# hkp-admin 契约复核无后端缺口标注

## 背景

- 前端契约源：`hkp-admin@feature/admin-business-platform:docs/codex`
- 最新前端提交：`80f5d130b7dc83b6d3d5402bb6198fc71efddbb9`
- 提交说明：`fix(admin): 修复系统设置模块入口校验`
- 前端 watcher 派工单生成时间：`2026-06-26 19:51:13 +0800`
- 契约目录变更结论：本次未修改 `docs/codex/**`，变更文件为 `src/constants/modules.ts`

本记录用于给前端可读取的 API 记录留痕：本轮按最新 `docs/codex/**` 契约与后端实现、DTO、鉴权规则、`release-records/frontend-api` 逐项复核，未发现需要补后端代码或补接口契约清单的真实缺口。

## 复核范围

- 管理端基础配置常量：
  - `/api/admin-config/constants/groups`
  - `/api/admin-config/constants/items`
  - `/api/admin-config/constants/resolve`
  - `/api/admin-config/constants/resolve-references`
  - `/api/admin-config/constants/items/{itemId}/references`
- 管理端导出下载中心：
  - `/api/admin-config/export-center/options`
  - `/api/admin-config/export-center/tasks`
  - `/api/admin-config/export-center/tasks/{taskId}`
  - `/api/admin-config/export-center/tasks/{taskId}/download`
  - `/api/admin-config/export-center/tasks/{taskId}/file`
  - `/api/admin-config/export-center/tasks/{taskId}/retry`
  - `/api/admin-config/export-center/estimate`
- 管理端会员档案高级筛选和导出筛选复用：
  - `/api/admin-config/members/profiles`
  - `/api/admin-config/members/exports`
  - `/api/admin-config/members/profiles/export`
- 小程序票务批量日历和年卡订单详情：
  - `/api/bff/tickets/products/calendar-batch`
  - `/api/admin-config/mini-program/tickets/products/calendar-batch`
  - `/api/bff/orders/{orderNo}`
  - `/api/bff/orders/{orderNo}/detail`
- 管理端小程序广告配置路径：
  - `/api/admin-config/content/mini-program/ad-pages`
  - `/api/admin-config/content/mini-program/ad-slots`
  - `/api/admin-config/content/mini-program/ads`
- 小程序运行态广告读取：
  - `/api/bff/content/mini-program/ads`
  - `/api/bff/content/mini-program/slots/{slotCode}/ads`
  - `/api/bff/content/mini-program/ads/{id}`

## 复核结论

- 本轮没有新增、删除、重命名或移动前端可见接口路径。
- 本轮没有发现请求字段、响应字段、错误码、鉴权或签名规则的新增后端缺口。
- `basic-config-constants.md` 中旧的“待后端实现”状态已由后端 `release-records/frontend-api/changes/2026-06-25-admin-constants-export-center-contract.md` 和当前控制器实现覆盖，本轮不再重复实现。
- `calendar-batch` 的 `includeSkuInventory=true` 和 `days[].skuInventories[]` 已在 BFF/admin-config DTO 和记录中覆盖；该接口仍为登录态只读接口，不要求签名，不是公开接口。
- 管理端小程序广告配置继续归口 `/api/admin-config/content/mini-program/**`，小程序运行态读取继续走 `/api/bff/content/mini-program/**`。
- 前端仓库 `hkp-admin` 本轮保持只读，未修改、未提交、未推送。

## 前端影响

- 前端无需因为本轮复核改接口路径、字段或调用方式。
- 前端若需要证明后端已完成复核，可读取本记录和 `api-change-log.md` 中对应行。
- 后续若 `docs/codex/**` 再出现新的契约变更，仍按最新前端契约重新比对。

## 验证

本地验证：

- `git diff --check` 通过。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-order-service -am compile` 通过。

UAT 探针：

- `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 OK`，`X-Trace-Id=60e34631b6af46febda5750e4a4e9e93`。
- 匿名 `GET /api/admin-config/constants/groups?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`X-Trace-Id=6c44b7a95e5d46b4b20b4911565f6b99`。
- 匿名 `GET /api/admin-config/export-center/tasks?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`X-Trace-Id=e302426e2b934c84aa4d116283bb6c01`。
- `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，`X-Trace-Id=1a9d21215cd545f1aa53e94f9589dd89`。
- 匿名 `POST /api/bff/tickets/products/calendar-batch` 携带 `includeSkuInventory=true` 返回 `401 AUTH_TOKEN_MISSING`，`X-Trace-Id=69633fcb68654b88be6dc99480c55856`。

## 发布说明

- 本记录只用于契约复核留痕，没有后端代码变更。
- 本轮不需要发布任何后端模块。
- 本轮不触发 Jenkins 或 UAT 部署。
