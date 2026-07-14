# 双日票类型与小程序短信凭证交付

## 基本信息

- 日期：2026-07-14
- 分支：uat
- 提交：见本次提交
- 发布环境：待发布
- 影响端：后端管理平台 / hkp-admin / 小程序
- 影响模块：`admin-config`、`order`、`hkp-admin`、`hkp-mp`
- 变更类型：枚举新增 / 数据迁移 / 响应行为调整

## 变更摘要

票务商品 `productType` 新增 `doubleDay`，后台显示为“双日票”。双日票仍按普通智游宝门票完成出票、票实例、状态同步、短信和退款链路；小程序订单响应在二维码补查之前移除该订单行对应的 `ticketVouchers[]` 元素，不再把二维码返回给小程序。

## 涉及接口

| 方法 | Path | 变更后行为 |
| --- | --- | --- |
| GET/POST/PUT | `/api/admin-config/ticket/products**` | `productType=doubleDay` 合法，展示含义为“双日票” |
| GET | `/api/admin-config/orders` | `productType=doubleDay` 可按订单项下单快照筛选双日票订单 |
| GET | `/api/bff/tickets/products` | 商品响应可能返回 `productType=doubleDay` |
| GET | `/api/bff/orders`、`/page`、`/{orderNo}`、`/{orderNo}/detail` | 订单项快照为 `doubleDay` 时不返回对应 `ticketVouchers[]`；混合订单保留其他票 |
| GET | `/api/bff/orders/{orderNo}/status-snapshot` | 保留双日票无票码的 `ticketStatus/usedNum/totalNum` 状态摘要，不包含二维码 |

## 判断与兼容规则

- 长期判断只认 `park_order_item.attributes.productType=doubleDay` 下单快照，不按标题、商品编码、智游宝商品编码或当前商品主数据动态判断。
- 图片隐藏发生在 `SEND_CODE_IMG_REQ` 补查之前，因此双日票不会为展示目的再次查询智游宝二维码。
- `SEND_CODE_REQ` 出票、有效出票后的 `SEND_SM_REQ` 短信、票实例、智游宝状态同步和退款链路不变；状态快照继续保留不含票码/图片的状态与核销次数。
- 全双日票订单 `ticketVouchers=[]`；混合订单只移除双日票履约行。
- 历史 `sameDay` 普通票仍返回原有智游宝凭证，避免误伤曾复用 10943、10944 商品编码的旧订单。
- 10943—10945 迁为 `doubleDay` 后继续保留 `badgeText=当日票`，维持仅在当天展示的规则；10940—10942 继续沿用普通预售票的非当天可售口径。

## V98 精准迁移

V98 只有在商品编码和当前智游宝商品编码同时命中时，才把商品主数据改为 `doubleDay`：

| productCode | zhiyoubaoGoodsCode |
| --- | --- |
| `10940` | `PST202501171026761` |
| `10941` | `PST20241030992423` |
| `10942` | `PST20161110078616` |
| `10943` | `PST202607091174328` |
| `10944` | `PST202607091174329` |
| `10945` | `PST202607091174330` |

旧 10943、10944 普通当日票分别使用 `PST20240911970231`、`PST20240911970234`，不会命中本次商品迁移。V98 不修改 `park_order_item` 历史下单快照；生产只读核对显示当前六组精确商品编码对应的 10 个既有订单已全部退款、无待使用订单，因此无需捆绑历史订单回填。

## 前端动作

- hkp-admin `TicketProductType` 增加 `doubleDay`，标签显示“双日票”；商品表单、列表、审核和订单筛选会自动出现该选项。
- hkp-mp 从现有 `items[].attributes.productType` 识别双日票，在稳定有效状态显示“入园凭证通过短信发送”，退款/关闭/失败订单不显示该提示；空 `ticketVouchers[]` 不生成二维码。详情页保留既有状态轮询，用于智游宝核销状态兜底同步，直到订单进入使用/退款终态。
- 小程序不得从订单号或状态快照自行生成二维码。

## 已知边界

当前 `SEND_SM_RES` 只记录调用结果，没有持久化最终短信投递状态。因此本次规则是“订单项属于双日票即隐藏二维码”，不是“短信确认送达后才隐藏”。短信调用失败时仍会隐藏；若业务需要失败后回退二维码，后续必须增加短信投递状态、重试和回退策略。

## 验证记录

- order 定向测试 69 个通过：详情纯双日票/混合票过滤、历史当日票不误伤、双日票仍要求履约、状态快照保留空票码的状态次数、商品类型与 Mapper/Flyway 契约。
- admin-config 与 order 模块编译通过；admin-config 本次 3 个精确测试通过（`sameDay/doubleDay` 保存、双日票错误履约拒绝、订单筛选类型）。仓库既有全量 `testCompile` 仍被已存在的旧 Shenda、会员 Mapper 和安全配置测试源码漂移阻断，与本次改动无关。
- hkp-admin 路由检查通过；全量类型检查仅剩既有 `MarketingWorkspace` 两处 `pendingReview` 映射缺失，本次变更文件无类型错误。
- hkp-mp 类型检查、分包边界、页面规范和禁用七鱼插件的微信小程序生产构建全部通过。
- Mapper XML 校验、SQL 泄漏扫描和三个仓库 `git diff --check` 通过。
- 生产建议按 `hkp-mp → order → admin-config(V98) → hkp-admin` 执行：先上线短信交付提示，再启用隐藏逻辑和商品类型；旧小程序本身已兼容空凭证并继续按订单状态轮询。
- 本次不执行 Jenkins 发布或生产部署。
