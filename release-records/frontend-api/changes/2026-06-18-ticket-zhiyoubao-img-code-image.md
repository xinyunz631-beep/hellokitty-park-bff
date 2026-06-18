# 小程序智游宝门票二维码 img 字段兼容

## 背景

- UAT 订单详情页报错“智游宝未返回可用门票二维码”。
- 排查发现智游宝 `SEND_CODE_IMG_REQ` 实际返回成功，图片字段名为 `img`，但 order-service 只把 `codeImage/qrImage/qrCodeUrl/qrCode/qrcode/codeImg/imageUrl` 识别为可用二维码。

## 后端变更

- order-service 将智游宝 `img` 纳入门票凭证图片判断。
- `ticketVouchers[].codeImage` 使用统一的智游宝图片识别结果，`img` 会映射到既有 `codeImage`。
- `ticketVouchers[].qrImage` 也兼容 `img`，`rawFields.img` 保留用于排查。

## 前端影响

- 小程序继续读取既有字段：
  - `ticketVouchers[].codeImage`
  - `ticketVouchers[].qrImage`
  - `ticketVouchers[].qrCodeUrl`
- 不需要新增 `img` 读取逻辑；`rawFields.img` 只作为排查字段，不建议页面直接依赖。
- 智游宝返回 `img` 时，订单详情不再返回 `ORDER_ZHIYOUBAO_CODE_IMAGE_UNAVAILABLE`。

## 涉及接口

- `GET /api/bff/orders/{orderNo}`，登录。
- `GET /api/bff/orders/{orderNo}/detail`，登录。

## 发布和验证

- 代码提交：`e6b37a3 fix(order): 兼容智游宝二维码img字段`
- 发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `order`，构建标识 `codex-zhiyoubao-img-20260618`。
- UAT 验证订单：`TKT2026061814132529521E45`
- 验证结果：order 详情返回 `OK`，`ticketVouchers[0].codeImage` 长度 13672，`rawFields.img` 长度 13672。
- 重复查询后 `thirdparty_api_call_log` 最新智游宝日志仍为 `110`，证明本地回填后不会重复补查智游宝二维码。
