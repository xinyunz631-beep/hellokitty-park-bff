# 快速通自产码与商米本地票码核销

日期：2026-06-19

## 影响范围

- 小程序订单详情：`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`
- 商米票码核销：`POST /api/bff/verifier/ticket-verifications/verify`
- 商米票码核销记录：`GET /api/bff/verifier/ticket-verifications`
- 后台票码核销：`POST /api/admin-config/ticket-verifications/verify`
- 后台票码核销记录：`GET /api/admin-config/ticket-verifications`

## 变更内容

- `fastPass` 分类的票务订单在支付成功后不再调用智游宝发码。
- `order-service` 为快速通订单本地生成二维码图片和票码实例，订单详情直接返回本地 `ticketVouchers[].ticketCode/voucherCode/qrCodePayload/codeImage`。
- 新增商米票码核销 BFF 路由 `/api/bff/verifier/ticket-verifications/**`，对 APK 继续复用 `couponCode/deviceNo -> verificationNo/couponCode/couponName/status/operatorName/verifiedAt/message` 这组最小契约。
- 新增 admin-config 公开票码核销路由 `/api/admin-config/ticket-verifications/**`，核销成功后同步更新：
  - `admin_ticket_instance`
  - `admin_ticket_instance_operation_log`
  - `park_order_fulfillment`
  - `park_order`
- 商米 APK 已切到新路由，并把核销页文案从“券码”改为“票码”；输入框移除了旧字符白名单，避免键盘楔入模式截断原始二维码内容。

## 前端影响

- 小程序快速通订单详情不再依赖智游宝 `img/codeImage` 查询；支付成功后刷新订单即可读取本地票码。
- 商米 APK 不能继续调用 `/api/bff/verifier/coupon-verifications/**` 核销快速通。
- 商米 APK 的请求体和响应体字段名没有变化，仍然使用 `couponCode/deviceNo` 与 `CouponVerificationResponse` 形状，所以不需要再改一轮本地数据库结构。

## 鉴权

- `POST /api/bff/verifier/ticket-verifications/verify`：公开
- `GET /api/bff/verifier/ticket-verifications`：公开
- `POST /api/admin-config/ticket-verifications/verify`：公开
- `GET /api/admin-config/ticket-verifications`：公开

这些路由不要求 `Authorization`，也不要求 BFF 签名；设备号仍然是唯一交易员标识。

## 本地验证

- 后端定向编译通过：
  - `mvn -q -DskipTests -pl hellokitty-park-order-service,hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`
- APK 编译通过：
  - `export JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home'; ./gradlew testDebugUnitTest assembleDebug`

## UAT 发布结果

- 后端提交：`79c14fc feat(multi): 新增快速通自产码与商米票码核销链路`
- 发布方式：服务器侧 Jenkins job shell fallback
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module order --module admin-config --module bff --build-number codex-fast-pass-local-verifier-79c14fc`
  - 说明：这次走的是 Jenkins 维护的服务器侧 shell 构建，不会生成普通 Jenkins Web 队列/Build 记录。
- 已发布模块：
  - `hellokitty-park-order-service`
  - `hellokitty-park-admin-config-service`
  - `hellokitty-park-bff-service`
- 运行验证：
  - `https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`
  - `GET /api/bff/verifier/ticket-verifications?page=1&pageSize=1&deviceNo=uat-smoke-device` 返回 `200 OK` 空列表
  - `GET /api/admin-config/ticket-verifications?page=1&pageSize=1&deviceNo=uat-smoke-device` 返回 `200 OK` 空列表

## 待 APK/业务联调复测

- 商米 APK 需要重新打包安装。
- 还需用真实快速通订单补 3 组业务复测：
  1. 快速通下单支付成功后，订单详情直接返回本地票码和二维码。
  2. 商米扫码核销后，订单详情 `ticketStatus/usedNum` 立即变化。
  3. 后台 `ticket/instances`、`ticket-verifications`、`orders/fulfillment/ticket-verifications` 与小程序订单详情同单一致。
