# 商米核销设备直连智游宝

## 基本信息

- 日期：2026-06-10
- 分支：`uat`
- 影响端：商米核销 App
- 变更类型：鉴权变化、请求字段兼容、查询口径调整、智游宝模板兼容

## 变更摘要

商米核销 App 可不登录直接调用券码核销和核销记录接口，后端按 `deviceNo` 识别核销设备并代理智游宝主动核销。请求同时兼容 `couponCode/couponNo` 和 `deviceNo/deviceCode/terminalNo` 字段名，智游宝 XML 模板的设备占位符也兼容 `${deviceNo}`、`${deviceCode}`、`${terminalNo}`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/coupon-verifications/verify` | 必须携带核销登录 Token；记录归属当前操作员 | 公开接口；请求体提交券码和设备号，记录归属设备号 | 可直接提交 `{ couponCode, deviceNo }`；旧字段 `couponNo/deviceCode/terminalNo` 也兼容 |
| GET | `/api/admin-config/coupon-verifications` | 必须携带核销登录 Token；返回当前操作员记录 | 公开接口；按 query `deviceNo` 返回该设备记录 | 调用时必须传 `deviceNo`，分页仍为 `page/pageSize` |

## 请求变化

- 鉴权变化：`/api/admin-config/coupon-verifications` 和 `/api/admin-config/coupon-verifications/**` 进入 admin-config 公开路径，不要求 `Authorization`。
- 字段兼容：`couponCode` 兼容别名 `couponNo`；`deviceNo` 兼容别名 `deviceCode`、`terminalNo`。
- 记录查询：新增必填 query `deviceNo`；缺失返回 `ADMIN_COUPON_DEVICE_NO_MISSING`。
- 服务端归属：`operatorAccountNo` 写入设备号截断值，`operatorName` 写入 `设备-<deviceNo>`，不再依赖登录账号。
- 数据库：新增版本化兜底迁移 `V27__create_coupon_verification_tables.sql`，确保 UAT 存在 `admin_coupon_verification` 表和设备号查询索引。

## 智游宝配置

- `hellokitty.thirdparty.zhiyoubao.verification.payload-template` 必须包含 `${couponCode}`。
- 设备占位符至少包含 `${deviceNo}`、`${deviceCode}`、`${terminalNo}` 之一。
- 后端会将三个设备占位符统一替换为请求中的设备编号。

## 验证记录

- 本地联编通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-thirdparty-service -am compile`。
- 本地定向单测通过：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-thirdparty-service -am -Dtest=CouponVerificationServiceTest,ZhiyoubaoGatewayClientVerificationTest,AdminConsoleSecurityPropertiesTest -Dsurefire.failIfNoSpecifiedTests=false test`。
- 静态检查通过：`git diff --check`；触达 Java 文件未发现业务 SQL；`thirdparty-api` 和 common 下 thirdparty 包边界扫描无命中。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，提交 `6ab0cf7`，模块 `admin-config`、`thirdparty`。该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- UAT 数据库：当前 admin-config 未自动创建 Flyway schema history，已执行同源迁移文件 `V27__create_coupon_verification_tables.sql`；`admin_coupon_verification` 表存在，当前记录数为 0。
- UAT smoke：`GET /api/admin-config/coupon-verifications` 匿名返回 `400 ADMIN_COUPON_DEVICE_NO_MISSING`；`GET /api/admin-config/coupon-verifications?deviceNo=SUNMI-T2&page=1&pageSize=5` 匿名返回 `200 OK`、`data=[]`；`/api/admin-config/status` 返回 `200 UP`。
- 真实核销仍需智游宝测试券和 UAT 三方参数。
