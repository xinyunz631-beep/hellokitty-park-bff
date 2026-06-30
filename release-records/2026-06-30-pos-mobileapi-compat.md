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
