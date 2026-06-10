# 商米核销智游宝 UAT 网关联通

## 基本信息

- 日期：2026-06-11
- 环境：UAT
- 影响端：商米核销 App
- 变更类型：三方配置生效/供应商响应兼容

## 变更摘要

已在 UAT 运行配置中补齐智游宝网关地址和账号凭据，密钥仅保存在服务端运行配置，不进入 Git 仓库和前端文档。

同时修复 thirdparty-service 对智游宝响应头的兼容问题。供应商实际返回的 `Content-Type` 为 `xml;charset=utf-8`，不是标准 MIME 形态；后端改为原始读取响应体后再解析 XML，避免 Spring 消息转换器在进入业务解析前失败。

## 前端影响

- APK/BFF 请求路径、请求体、字段名不变。
- 核销请求仍走 `POST /api/bff/verifier/coupon-verifications/verify`，提交 `{ couponCode, deviceNo }`。
- UAT 已从“智游宝核销服务暂不可用”推进到供应商业务返回；测试假券码会返回 `ADMIN_COUPON_VERIFICATION_REJECTED`，消息为“外部订单号不存在”。
- 真券核销仍需使用智游宝已存在订单/券码；当前假券码拒绝属于供应商业务校验结果。

## UAT 配置状态

- Nacos Data ID：`hellokitty-park-thirdparty-service.yaml`
- `hellokitty.thirdparty.zhiyoubao.gateway-url`：SET
- `hellokitty.thirdparty.zhiyoubao.corp-code`：SET
- `hellokitty.thirdparty.zhiyoubao.username`：SET
- `hellokitty.thirdparty.zhiyoubao.private-key`：SET
- `hellokitty.thirdparty.zhiyoubao.verification.transaction-name`：`CHECK_STATUS_QUERY_REQ`
- `hellokitty.thirdparty.zhiyoubao.verification.payload-template`：EMPTY，使用服务内置 PDF 默认模板

## 验证记录

- UAT Nacos 发布前已备份原配置：`/opt/hellokitty-park/backups/nacos/hellokitty-park-thirdparty-service.yaml.bak.20260611005444`。
- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-thirdparty-service -am compile`。
- 代码提交：`690603c fix(thirdparty): 兼容智游宝非标准响应类型`。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `thirdparty`，服务健康：`/actuator/health` 返回 `UP`。
- BFF 复测：

```http
POST https://hellokitty-uat.yoursite.xin/api/bff/verifier/coupon-verifications/verify
Content-Type: application/json

{"couponCode":"TEST-CODE-ZYB-CONFIG-003","deviceNo":"SUNMI-TEST-DEVICE"}
```

响应：

```json
{"success":false,"code":"ADMIN_COUPON_VERIFICATION_REJECTED","message":"外部订单号不存在","data":null}
```

- BFF traceId：`04f656eb1eda43a79f6d44e2f4ca3c93`。
- thirdparty 日志：`thirdparty.zhiyoubao.http.success transaction=CHECK_STATUS_QUERY_REQ code=6`。
