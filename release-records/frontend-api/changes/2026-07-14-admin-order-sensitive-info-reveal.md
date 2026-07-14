# 管理端票务订单敏感信息按需查看

## 基本信息

- 日期：2026-07-14
- 影响端：后端管理平台、hkp-admin
- 变更类型：响应字段新增 / 新增敏感读取接口 / 权限与审计收口
- 普通详情：`GET /api/admin-config/orders/{id}`
- 明文读取：`POST /api/admin-config/orders/{id}/sensitive-info/{field}/reveal`

## 背景

订单详情需要让具备业务权限的票务运营在必要时查看会员手机号、联系人手机号或票务身份证号，同时不能让普通详情、订单扩展字段、前端日志或浏览器缓存持续暴露敏感明文。

本次将“默认脱敏展示”和“用户主动按单字段查看明文”拆成两条接口边界。普通订单详情不返回可直接展示的敏感明文；明文只通过独立 POST 接口按需读取，并接受细粒度权限、票务数据域和安全审计约束。

## 接口变更

### 普通订单详情

`GET /api/admin-config/orders/{id}`

- `OrderRecord` 新增可选字段 `ticketIdCardMasked`，仅票务订单有身份证数据时返回。
- `memberPhone`、`contactPhone` 默认返回脱敏展示值。
- `items[].contextFields` 不得透传手机号、身份证或其它证件号明文；`travelerPhone/travelerIdCard/holderPhone/holderIdCard/certificateNo` 等涉敏属性必须过滤或脱敏。
- 前端不得从 `contextFields`、订单快照或其它兼容字段回退拼装敏感明文。

### 按需读取明文

`POST /api/admin-config/orders/{id}/sensitive-info/{field}/reveal`

| 项目 | 合同 |
| --- | --- |
| `id` | 订单号或订单数据库 ID，与订单详情接口一致 |
| `field` | 仅允许 `memberPhone`、`contactPhone`、`ticketIdCard` |
| 请求体 | 无 |
| 成功响应 | `{ "field": "<请求字段>", "value": "<敏感明文>" }`；文档、测试输出和日志不得写入真实 `value` |
| 缓存 | 响应头必须包含 `Cache-Control: no-store` |
| 业务范围 | 仅票务订单；商城、酒店和餐饮订单不得通过该接口读取明文 |

该接口必须使用 POST，不得增加 GET 明文别名。每次调用只允许读取一个字段，禁止批量字段入参、默认预取或打开详情时自动请求。

## 权限和数据域

- `SUPER_ADMIN` 可以使用；非 `SUPER_ADMIN` 必须具备已启用的 `TICKET_OPERATOR` 角色，并同时具备普通订单读取权限 `API_ADMIN_ORDER_READ`、按钮权限 `ORDER_SENSITIVE_VIEW` 和敏感接口权限 `API_ADMIN_ORDER_SENSITIVE_READ`。
- V97 仅新增并授权 `ORDER_SENSITIVE_VIEW`、`API_ADMIN_ORDER_SENSITIVE_READ`；`TICKET_OPERATOR` 所需的 `API_ADMIN_ORDER_READ` 已由 V91 授权。
- `TICKET_OPERATOR` 只能读取其票务数据域内的订单；知道其它订单号不代表有权读取。
- 无权限、非票务订单、越过数据域或不支持的 `field` 均不得返回 `value`。

## 安全审计

- 成功查看和拒绝查看都必须记录审计结果，能够关联操作账号、目标订单、请求字段、结果和 trace。
- 审计记录、应用日志、访问日志、异常对象和 trace 上下文不得包含明文 `value`。
- 通用接口调试日志必须对普通订单详情和 reveal 响应禁日志或整体省略，不能仅对请求头做脱敏。
- 前端不得把 reveal 响应写入控制台、本地存储、会话存储、URL、埋点或错误上报。

## hkp-admin 改造要求

- 普通详情始终优先展示后端脱敏值；前端应增加保守脱敏兜底，非预期格式不得原样回显。
- 只有票务订单、当前账号具备敏感查看权限且对应脱敏字段非空时显示“小眼睛”。
- 用户点击“小眼睛”后才调用对应单字段 reveal 接口；手机号和身份证号分别维护 loading 与当前详情内存缓存。
- 请求失败继续保留脱敏值，不得用普通详情字段或其它快照猜测明文。
- 关闭订单详情或切换订单时清空全部已读取明文；迟到响应不得写回新的订单详情。
- 明文只用于当前可见详情，不参与列表、当前页导出或筛选条件。

## 兼容性

- `ticketIdCardMasked` 是可选新增字段，旧前端忽略后不影响其它订单详情字段。
- `memberPhone/contactPhone` 字段名保持不变，但普通详情的返回语义统一为脱敏展示值。
- 宽泛订单读权限 `API_ADMIN_ORDER_READ` 只是非超级管理员的前置条件，不能替代 `ORDER_SENSITIVE_VIEW` 和 `API_ADMIN_ORDER_SENSITIVE_READ` 两项敏感读取权限。

## 发布与验证

- 需要发布：`hellokitty-park-admin-config-service`、hkp-admin。
- 不需要小程序改造。
- 发布后至少验证：无敏感权限账号无“小眼睛”且接口被拒绝；票务运营只能查看票务数据域内订单；超级管理员可按三个字段逐一查看；非票务订单被拒绝；普通详情和 `contextFields` 无明文；成功与拒绝审计均不含明文；响应为 `no-store`；关闭详情或切单后前端明文状态被清空。
