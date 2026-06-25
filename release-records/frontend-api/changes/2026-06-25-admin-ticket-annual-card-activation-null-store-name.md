# 2026-06-25 管理端年卡激活空点位名称兼容

## 基本信息

- 日期：2026-06-25
- 分支：`uat`、`prod`
- 提交：见本次 git 提交
- 发布环境：待发布 `admin-config`、`order`
- 影响端：后端管理平台、hkp-admin
- 变更类型：运行时修复 / 请求字段兼容 / 无新增路径

## 背景

生产验证中，后台年卡激活提交 `POST /api/admin-config/ticket/annual-cards/{cardId}/activate` 失败。请求里 `activationStoreName` 为空，后端在写 `activation_logs` 的 `jsonb_build_object` 时没有给该 nullable 文本参数显式类型，PostgreSQL 无法推断参数类型，返回 SQL 异常。

问题卡示例：

- 年卡 ID：`AC202606251844049726BA7C`
- 年卡号：`HKPYP20260625184404477C4558`

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/ticket/annual-cards/{cardId}/activate` | `activationStoreName` 为空时可能写激活日志失败并返回接口失败 | `activationStoreName` 可缺省或为空；后端按文本类型写入激活日志，正常激活年卡 | 前端无需强制传点位名称；有点位名称时可继续传 |
| GET | `/api/admin-config/ticket/annual-cards` | 部分历史年卡资产 `memberNo` 为空，激活后会员详情可能仍查不到该资产 | 激活时按 `externalUserId` 优先、再按持卡手机号回填 `memberNo` | 前端无需改字段 |
| GET | `/api/admin-config/members/profiles/{memberNo}` | 依赖 `memberNo` 关联展示年卡资产 | 激活后资产可归属到当前会员档案 | 前端无需改字段 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：`activationStoreName` 明确为可选字段，可不传或传空值
- Header/鉴权变化：无；管理接口仍使用控制台 `Authorization: Bearer <accessToken>` 和对应后台权限

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增业务码
- 数据行为：
  - 激活成功后 `member_annual_card.status` 从 `PENDING_ACTIVATION` 更新为 `ACTIVE`。
  - 激活日志允许 `activationStoreName=null`。
  - 激活时同步 `park_order_fulfillment.voucher_payload.status=ACTIVE`，避免履约快照仍显示待激活。
  - 激活时若年卡资产缺少 `memberNo`，后端优先按 `externalUserId` 匹配当前微信会员，再按持卡手机号匹配会员档案。

## 订单侧兼容

新支付年卡订单创建年卡资产时，会同步按 `externalUserId + 持卡手机号` 回填 `memberNo`，避免后续后台会员详情无法按会员编号查询到年卡资产。

## 验证记录

- 环境：本地
- 请求/用例：
  - `TicketAdminMapperXmlTest#activateAnnualCardShouldTypeNullableJsonLogParameters`
  - `UnifiedOrderServiceTest#handlePaymentPaidShouldCreateAnnualCardAssetWhenCardRuleUsesLooseMapString`
  - `mvn -pl hellokitty-park-admin-config-service,hellokitty-park-order-service -am -DskipTests -Dcode.quality.skip=true compile`
- 结果：通过
- 备注：发布 `admin-config` 后，用问题卡 `AC202606251844049726BA7C` 重新激活应不再因空 `activationStoreName` 失败；发布 `order` 后，新年卡订单会带会员编号生成资产。

## 发布说明

需要发布 `admin-config`、`order`。本次仅提交代码和接口记录，不触发 Jenkins 发布。
