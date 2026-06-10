# 商米核销智游宝 PDF 验码交易修复

## 基本信息

- 日期：2026-06-11
- 环境：UAT
- 影响端：商米核销 App
- 变更类型：三方交易映射修复/错误码修复

## 变更摘要

根据《智游宝平台发码验码接口开发指南》，当前 PDF 中可直接落地的是 `CHECK_STATUS_QUERY_REQ` 检票状态查询和 `QUERY_SUB_ORDER_CHECK_RECORD_REQ` 检票记录查询，没有独立主动核销交易示例。后端将商米设备扫码后的默认验码交易调整为：

```text
transactionName = CHECK_STATUS_QUERY_REQ
payload = <orderRequest><order><orderCode>${couponCode}</orderCode></order></orderRequest>
```

如果 UAT Nacos 中 `hellokitty.thirdparty.zhiyoubao.verification.transaction-name` 或 `payload-template` 为空，thirdparty-service 会回落到上述 PDF 默认交易和模板，不再直接报“智游宝核销交易名未配置”。

## 前端影响

- APK 请求路径、请求体、字段名不变。
- `deviceNo` 仍作为本系统交易员标识，由 admin-config 保存到核销记录。
- 智游宝 PDF 默认验码模板不向智游宝提交设备号；如供应商后续提供主动核销交易，可在 Nacos 模板中加入 `${deviceNo}`、`${deviceCode}` 或 `${terminalNo}`。
- 若智游宝返回 `checkStatus=checked`，或 `alreadyCheckNum >= needCheckNum`，后端会按已完成检票拒绝本次核销。

## 验证记录

- PDF 已确认包含 `CHECK_STATUS_QUERY_REQ` 检票状态查询和 `QUERY_SUB_ORDER_CHECK_RECORD_REQ` 检票记录查询，未包含独立主动核销交易示例。
- 本地定向单测通过：`~/.local/bin/mvn -q -pl hellokitty-park-thirdparty-service -Dtest=ZhiyoubaoGatewayClientVerificationTest test`。
- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-thirdparty-service -am compile`。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `thirdparty`，提交 `41d8c30`；该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- UAT 复测 BFF 核销入口，thirdparty 日志已不再报“智游宝核销交易名未配置”，已进入 `envelope/send` 配置校验。
- 当前 UAT 阻塞：`ZHIYOUBAO_GATEWAY_URL`、`ZHIYOUBAO_CORP_CODE`、`ZHIYOUBAO_USERNAME`、`ZHIYOUBAO_PRIVATE_KEY` 均未配置，最新错误为“智游宝网关地址未配置”。需要在 Nacos 或服务环境配置真实智游宝网关地址、企业码、用户名和私钥后才能完成真实券联调。
