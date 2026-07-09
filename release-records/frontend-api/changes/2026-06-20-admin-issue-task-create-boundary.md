# 管理端发券任务创建输入边界收紧

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`774facb fix(admin-config): 收紧发券任务创建输入边界`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求边界收紧 / 无新增路径

## 变更摘要

管理端新建单会员发券任务时，后端不再接受 `targetMemberNo/targetMemberName/memberVerifyStatus` 这类由前端伪传的会员识别与校验结果字段，单会员创建只以手机号作为收件人输入事实。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/issue-tasks` | 后端会原样接收并存储 `targetMemberNo/targetMemberName/memberVerifyStatus` | 后端忽略这三类字段，只保留手机号和任务配置本身 | `hkp-admin` 继续只提交 `targetMobile` |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - 后端现在忽略 `targetMemberNo`
  - 后端现在忽略 `targetMemberName`
  - 后端现在忽略 `memberVerifyStatus`

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - 新建任务返回仍包含脱敏 `targetMobile`
  - 新建任务返回不再包含前端伪传的 `targetMemberNo/targetMemberName/memberVerifyStatus`
  - `approvalStatus/taskStatus` 继续以后端默认值 `draft/waiting` 生成

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin@8431f4e` 已经把单会员创建 payload 收口成只提交 `targetMobile`
- 兼容策略：
  - 旧前端如果仍误传 `targetMemberNo/targetMemberName/memberVerifyStatus`，后端直接忽略，不报错、不落库

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/issue-tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 备注：
  - 这次只收紧创建输入边界，不改变后续 `PATCH /issue-tasks/{id}/operation` 的执行语义
