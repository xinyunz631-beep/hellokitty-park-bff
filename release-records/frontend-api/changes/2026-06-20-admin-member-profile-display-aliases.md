# 管理端会员详情子表展示别名补齐

日期：2026-06-20

## 影响范围

- 会员详情：
  - `GET /api/admin-config/members/profiles/{memberNo}`
- 成长值记录：
  - `GET /api/admin-config/members/growth/records`

## 变更内容

### 1. 会员 360 详情子表补齐展示别名

- `couponHoldings`
  - 新增 `orderNoDisplay`
  - 当前直接镜像既有 `businessNo`
- `transactionRecords`
  - 新增 `orderNoDisplay`
  - 当前直接镜像既有 `orderNo`
- `pointsRecords`
  - 新增 `orderNoDisplay`
  - 当前直接镜像既有 `orderNo`

### 2. 成长值记录列表补齐展示别名

- `growthRecords`
  - 新增 `bizNoDisplay`
  - 当前直接镜像既有 `bizNo`

## 前端影响

### hkp-admin

- 会员 360 详情子表切到 `orderNoDisplay/bizNoDisplay` 后，不再因为后端缺字段而展示空白单号列。
- 这次只是响应字段补齐：
  - 无新增路径
  - 无新增必填请求字段
  - 无旧字段删除

## 本地验证

- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MemberAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- `git diff --check`

## UAT 发布结果

- 运行时代码提交：`a56ab6b fix(admin-config): 补齐会员详情展示别名字段`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `UP`
- 外部匿名探针：
  - `GET /api/admin-config/members/profiles/MBR-SMOKE` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `GET /api/admin-config/members/growth/records?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 备注

- 这次只补当前前端已经切到的展示别名字段。
- 会员详情 `growthRecords` 子表是否要并回 `/members/profiles/{memberNo}`，不在这次最小修复范围内。
