# 小程序会员收藏数对齐真实收藏链路

日期：2026-06-20

## 影响范围

- 小程序会员 CRM：
  - `GET /api/bff/crm/profile`
  - `GET /api/bff/crm/center`

## 变更内容

- 前端 `hkp-mp` 最新会员页开始在 `/pages/member/index` 真实读取 `crm/profile.favoriteCount` 展示商品收藏数。
- 后端商城收藏链路当前真实数据存放在 BFF Redis：
  - `GET /api/bff/mall/favorites`
  - `POST /api/bff/mall/favorites`
  - `DELETE /api/bff/mall/favorites/{productId}`
- 本次把 `crm/profile.favoriteCount` 和 `crm/center.profile.favoriteCount` 的输出收紧成：
  - 优先读取当前 token 用户在商城收藏 Redis 中的真实收藏条数
  - 如果收藏存储暂不可用，再回退 member-service 原有 `favoriteCount`

## 前端影响

### hkp-mp

- 会员页“商品收藏”指标现在会和真实收藏列表一致。
- 不新增路径，不新增字段；只修正既有 `favoriteCount` 的来源口径。

## 鉴权

- `/api/bff/crm/profile`
- `/api/bff/crm/center`
  - 都是登录接口
  - 当前会员身份继续只由 token 决定

## 本地验证

- `mvn -q -pl hellokitty-park-bff-service -am -Dtest=BffCrmViewsTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-bff-service -am -DskipTests compile`
- `git diff --check`

## UAT 发布结果

- 运行时代码提交：`eca4bd9 fix(bff): 对齐会员收藏数真实链路`
- 发布模块：`bff`
- 发布方式：服务器侧 Jenkins job shell fallback
- 部署脚本内：
  - `127.0.0.1:8080/actuator/health -> {"groups":["liveness","readiness"],"status":"UP"}`
- 外部探针：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health -> 200 UP`
  - 匿名 `GET /api/bff/crm/profile -> 401 AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/crm/center -> 401 AUTH_TOKEN_MISSING`

## 仍待业务联调

1. 登录同一账号先收藏 2 个商品，再进会员页确认 `favoriteCount=2`
2. 删除 1 个收藏后刷新会员页，确认 `favoriteCount` 同步变成 `1`
3. 收藏链路 Redis 异常时，会员页资料不应整体失败，只允许 `favoriteCount` 回退旧值
