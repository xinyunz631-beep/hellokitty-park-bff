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
