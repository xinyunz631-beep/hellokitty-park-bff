# 管理端定向发券实例模板身份回填

- 日期：2026-06-22
- 影响端：后端管理平台、hkp-admin、小程序、hkp-mp
- 类型：行为修复/响应事实修正/无新增路径

## 背景

`hkp-admin@3de6b2f09` 的浏览器严格链路复核发现：后台完成“新建模板 -> 新建批次 -> 定向发券执行”后，`GET /api/admin-config/marketing/coupon-instances` 查到的新券实例把 `couponTemplateId` 写成占位值 `coupon_template`，`couponTemplateName` 为空。这样会让后台会员券实例、小程序我的券和可用券都失去真实模板身份。

## 本次修复

后端本地已在发券执行链路补齐模板身份继承：

1. `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` 执行或重试时，如果内容项只带 `couponBatchId/batchId`、没有显式 `couponTemplateId`，后端会从真实批次 `templateId/templateTitle` 和模板记录回填 `couponTemplateId/couponTemplateName/batchTitle`。
2. `crm_member_coupon_instance` 新生成券实例会写入真实 `template_no`，不再落占位值 `coupon_template`。
3. 同步到 `promotion_member_coupon` 的 `template_no` 也改用同一真实模板号，保证小程序 `GET /api/bff/member/coupons`、`GET /api/bff/promotion/coupons/available` 继续走同一模板身份。

## 受影响接口

| 方法 | 路径 | 变化 |
| --- | --- | --- |
| PATCH | `/api/admin-config/marketing/issue-tasks/{id}/operation` | 执行/重试时按真实批次和模板事实补齐 `couponTemplateId/couponTemplateName/batchTitle` |
| GET | `/api/admin-config/marketing/coupon-instances` | 新生成券实例返回真实 `couponTemplateId/couponTemplateName`，不再回落占位模板号 |
| GET | `/api/admin-config/marketing/coupon-instances/{couponNo}` | 同上，详情回显真实模板身份和批次来源 |
| GET | `/api/bff/member/coupons` | 后台发券生成的同一 `couponNo` 会带同源真实模板身份 |
| GET | `/api/bff/promotion/coupons/available` | 可用券过滤继续基于同一真实模板身份，不再因为占位模板号失配 |

## 前端影响

- `hkp-admin` 不需要改请求结构。
- 后台会员券实例列表、详情和相关筛选现在可以直接依赖真实 `couponTemplateId/couponTemplateName`。
- 小程序后续按同一 `couponNo` 做“我的券/可用券/订单确认用券”验收时，不应再看到占位模板号 `coupon_template`。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- `git diff --check`

## UAT 发布结果

- 2026-06-22 已通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-1b48fb5-cb62172-838c141` 发布 `admin-config,bff,order,member`。
- 外部 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`X-Trace-Id=e38439a4994a4f10a1afd36fd4597c64`。
- 本发布窗口没有后台登录态和可复用的定向发券样例会员，未对 `/api/admin-config/marketing/coupon-instances`、`/api/bff/member/coupons`、`/api/bff/promotion/coupons/available` 做业务数据回读。
- 如需继续验证 `couponTemplateId/couponTemplateName/batchTitle` 是否已按真实模板事实回填，需要用后台账号执行具体发券任务后再回查券实例列表与详情。
