# 智游宝普通单码展示页解析兼容

- 日期：2026-10-04
- 分支：`uat` → `prod`
- 影响端：小程序订单详情
- 类型：图片解析行为修复，无请求或响应字段变化
- 发布模块：`thirdparty`；无需前端修改或数据库迁移

普通智游宝二维码展示页直接使用 `<img id="img" src="gmCheckCode.htm?...">`。原解析器只识别多码页面的景区按钮，得到展示页链接后仍报 `ZHIYOUBAO_CODE_PAGE_EMPTY`，调用日志摘要显示 `itemCount=0`。

## 行为

- 内部 `GET /api/thirdparty/order/zhiyoubao/orders/{orderCode}/code-images` 保留原多码解析；普通单码页面获取其实际二维码图片，返回一项有效 `codeImage`。
- 相对图片地址按展示页解析，支持 HTML 属性顺序、引号及实体转义；仅接受同源二维码图片端点。
- 实际图片字节用于判断格式，兼容供应商声明 GIF 而实际返回 JPEG 的响应；HTTP 错误和 HTML 错误页不会当作二维码。
- 图片获取异常使用内部错误码 `ZHIYOUBAO_CODE_IMAGE_FETCH_FAILED`，错误消息不包含图片地址的票务参数或响应正文；订单详情沿用原有失败回退。
- 单码页面未提供的子票编号、核销状态等元数据为空；不从页面地址虚构票码，由订单模块沿用已有履约信息。
- `GET /api/bff/orders/{orderNo}` 和 `/detail` 沿用现有 `ticketVouchers[].codeImage` 展示，前端无需变更。
- 本次图片解析不修改订单状态，也不恢复已退票的可核销状态。

## 验证与发布

- `ZhiyoubaoShortLinkCodeImageServiceTest` 27 项定向测试全部通过，使用合成页面和 mock HTTP 验证普通单码、原多码、图片格式及错误响应；测试不包含生产票码。
- 已只读确认问题链接为普通单码模板，真实图片请求返回 200；长短链接均无多码按钮。
- 编译后的实际解析器和图片校验方法读取真实页面，解析到 1 张图；只读 GET 返回 200、10358 字节 JPEG，图片校验及 base64 编码通过。未调用生产订单接口或写入履约数据。
- `git diff --check` 及静态消费链审核通过。
- 发布 `thirdparty` 后复验有效普通门票订单详情及套票多码展示。
