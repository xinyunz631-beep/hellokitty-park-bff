# 2026-06-30 POS 旧 CRM mobileapi 兼容接口

## 背景

POS 后续只切换域名，不调整原有旧 CRM mobileapi 表单协议。生产网关入口参考 `https://ty.hellokittypark.cn`，网关/nginx 需要将 `/mobileapi/control/*` 和 `/control/mobileapi/*` 转发到 `hellokitty-park-thirdparty-service`。

## 接口

- `POST /mobileapi/control/login`
- `POST /mobileapi/control/tryCalcOrder`
- `POST /mobileapi/control/confirmOrder`
- `POST /mobileapi/control/tryCalcReturnGoods`
- `POST /mobileapi/control/confirmReturnGoods`
- 同时兼容 `/control/mobileapi/*` 路径。

## 配置

Nacos Data ID `hellokitty-park-thirdparty-service.yaml` 新增：

- `hellokitty.thirdparty.pos-mobile-api.enabled`
- `hellokitty.thirdparty.pos-mobile-api.username`
- `hellokitty.thirdparty.pos-mobile-api.password-sha256`
- `hellokitty.thirdparty.pos-mobile-api.token-ttl`

密码只配置 SHA-256 小写十六进制摘要，不配置明文。

## 生产配置处理

- 2026-06-30 已从 POS 日志确认旧系统登录账号口径，生产 Nacos 已补充 `pos-mobile-api` 配置，密码仅保存 SHA-256 摘要。
- 2026-06-30 已在 `ty.hellokittypark.cn` 的 nginx 配置中加入 `/mobileapi/control/*` 与 `/control/mobileapi/*` 到 `hkp_thirdparty` 的转发，配置备份：`/etc/nginx/conf.d/zz-hellokitty-ty-ssl.conf.bak-pos-mobileapi-20260630185733`。
- 生产 Nacos 配置变更前备份：`/tmp/hellokitty-thirdparty-service-nacos-20260630185715.yaml`。

## 发布模块

- `hellokitty-park-common`
- `hellokitty-park-member-service`
- `hellokitty-park-thirdparty-service`

## 验证

- 会员码反解：小程序会员码 `MEMBER_CODE_TOKEN:*` 可反查会员身份。
- POS 登录：返回旧 CRM 风格 `externalLoginKey`。
- POS 试算：返回 `productAmount`、`favorable`、`amount`、`paymentMethodList`、`productPromoCodeList`、`productList`。
- POS 确认：按 `billNum` 幂等核销优惠。
- POS 退货：按 `orderId` 和 `productInfo` 试算/确认退货，确认时幂等调用 promotion 退券。

## 2026-07-11 旧 POS 会员码兼容补充

- POS 不改造：服务端同时接受完整动态会员码，以及旧 POS 转为大写并截断到 50 字符后的会员码。
- 小程序展示码仍按 30 秒刷新；会员码反查映射延长为 3 分钟，减少扫码、收银和网络耗时导致的临界过期。
- `thirdparty-service` 将 `member-service` 返回的会员码过期等业务错误还原为旧 POS 可识别的错误响应，不再暴露 Feign 调用异常。
- `/mobileapi/control/*` 响应统一使用 `GB18030` 编码，兼容旧 Windows POS 的中文解析。
- 本地网页模拟器支持一键模拟“转大写并截断 50 字符”的真实 POS 行为，并可正确解码 `GB18030` 响应。
- 独立 Android 应用 `HKP POS模拟器` 支持扫码、登录、试算和确认下单；账号密码仅手工输入且不持久化，接口地址由构建参数注入。

### 本次发布模块

- `hellokitty-park-member-service`
- `hellokitty-park-thirdparty-service`

本记录只标记代码发布范围，不代表已触发 Jenkins 或已完成生产发布。

## 2026-07-12 动态会员码长度收口

- 新动态会员码改为 `H: + 10 位大写 Base36`，完整 `partyId` 固定为 12 字符，长度接近原老会员码但不暴露固定会员号；`H:` 命名空间避免与固定老会员号混淆。
- 12 字符短码仍按 30 秒刷新、反查映射保留 3 分钟；约 52 位令牌空间兼顾短码长度与碰撞安全。
- 新码经旧 POS 转大写和 50 字符截断后内容不变；服务端继续兼容旧 54 字符完整码、旧 POS 截断码和 50 字符紧凑码。
- 小程序只需继续展示后端返回的 `qrContent`，接口路径、字段和 30 秒刷新频率不变。

### 本次发布模块

- `hellokitty-park-member-service`

本记录只标记代码发布范围，不代表已触发 Jenkins 或已完成生产发布。
