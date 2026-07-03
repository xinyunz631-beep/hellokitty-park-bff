# 管理端订单详情会员与联系人手机号拆分

- 日期：2026-07-03
- 影响端：后端管理平台、hkp-admin
- 影响接口：`GET /api/admin-config/orders`、`GET /api/admin-config/orders/{identity}`、订单导出
- 类型：字段来源修复 / 无新增路径

## 背景

管理端订单列表和订单详情把 `memberPhone`、`memberName`、`memberNo` 从订单联系人字段推导，导致运营修改订单联系人手机号后，页面上的“会员”手机号也跟着变化。实际业务上，订单联系人手机号来自订单快照，会员手机号应来自 CRM 会员档案。

## 行为变更

- `memberNo` 优先读取 `crm_member_profile.member_no`，找不到会员档案时回退订单 `user_id`。
- `memberName` 优先读取 `crm_member_profile.nick_name`，找不到时回退订单联系人姓名。
- `memberPhone` 优先读取 `crm_member_profile.phone`，找不到时回退订单联系人手机号。
- `contactName`、`contactPhone` 继续只读取 `park_order.contact_name`、`park_order.contact_phone`。
- 会员档案通过订单 `user_id/external_user_id` 和会员 `member_no/external_user_id` 关联；外部用户 ID 匹配时带上订单 `platform/app_id`，使用单行 `LATERAL` 查询，避免会员表重复数据放大订单列表。

## 前端影响

- 前端字段名不变，不需要新增字段或改路径。
- 页面展示会出现“会员手机号”和“联系人手机号”不同的正常情况。
- 如果历史订单找不到会员档案，后端仍按旧逻辑回退联系人信息，保持兼容。

## 验证

- 本地新增仓库层单测覆盖 `memberPhone` 与 `contactPhone` 不同值时分别返回。
- 本地新增 XML 断言覆盖订单查询读取 `crm_member_profile.member_no/nick_name/phone`。
- 本地 `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。
- Java 业务 SQL 扫描通过，新增查询仍在 MyBatis XML。
- 定向 JUnit 被仓库既有 `testCompile` 缺类阻断，阻断项包括 `PageResult`、`InternalMiniProgramTicketController`、`ShendaBillClient` 等，与本次改动无关。
- 待发布模块：`admin-config`。
