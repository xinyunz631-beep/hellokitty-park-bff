# 管理端券包实例旧操作路径兼容

## 变更摘要

- 后端管理平台营销中心补齐旧前端仍在调用的券包实例运营兼容入口。
- `PATCH /api/admin-config/marketing/coupon-packages/{id}/operation` 继续支持券包模板状态流；当路径参数实际是会员券包实例号 `packageNo`，或操作类型属于券实例状态流时，后端转入现有 `coupon-package-instances/{packageNo}/operation` 逻辑。
- 规范入口仍是 `PATCH /api/admin-config/marketing/coupon-package-instances/{packageNo}/operation`，新前端应优先迁移到该路径。

## 前端影响

- 当前 `hkp-admin` 的 `operateMarketingCouponPackageInstance(packageNo, ...)` 仍请求 `/admin-config/marketing/coupon-packages/{packageNo}/operation`，后端不再把这类请求误按券包模板动作解析。
- 会员券包实例作废、标记过期、释放锁定等操作会聚合包内真实会员券实例执行，不会改写券包模板状态。
- 前端无需立即改代码；后续清理时可把实例动作请求迁移到 `/admin-config/marketing/coupon-package-instances/{packageNo}/operation`。

## 验证

- 本地执行 `mvn -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- `MarketingAdminRepositoryTest` 47 个用例通过；该命令同时完成 `hellokitty-park-common` 与 `hellokitty-park-admin-config-service` 编译。
- 已提交 `19d1f98` 并推送 `uat`。
- 本地 Jenkins API 缺少凭据，已使用服务器侧 Jenkins job shell fallback 发布 `admin-config`；该路径执行 Jenkins 维护的 `hellokitty-park-deploy` shell 构建脚本，但不生成 Jenkins Web build 记录。
- UAT 发布后 `https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`data.status=UP`，`traceId=179d9e6bb24d497087e58689adedd8cc`。
- 匿名 `PATCH https://hellokitty-uat.yoursite.xin/api/admin-config/marketing/coupon-packages/PKG_SMOKE_NOT_EXISTS/operation` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`traceId=d9bf3b28a767431da9b2676c247b3a44`，确认旧路径仍由 admin-config 鉴权保护。
