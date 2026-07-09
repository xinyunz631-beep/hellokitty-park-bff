# 小程序广告喜欢状态接口

## 背景

热玩项目详情页喜欢区域只在前端本地切换，没有调用后端接口，页面刷新后状态失效，也不会形成真实喜欢数。

## 变更

- BFF 新增 `GET /api/bff/content/mini-program/ads/{id}/like`，按当前登录态返回广告喜欢状态和实时喜欢总数。
- BFF 新增 `POST /api/bff/content/mini-program/ads/{id}/like`，请求体 `{ "liked": true|false }`，按当前登录态写入喜欢或取消喜欢。
- menu-service 新增内部同路径运行态接口，实际落库并返回状态。
- menu-service 新增迁移 `V2__create_mini_program_ad_like.sql`，创建 `mini_program_ad_like` 表。
- 喜欢总数 = 广告跳转参数中的运营基础 `likeCount` + 真实喜欢记录数；用户归属使用 BFF token 派生用户键，不接收前端传入的会员或 openId。
- menu-service 可见广告聚合、资源位列表和详情返回时，会把已有 `jumpTarget/jumpPath` 中的 `likeCount` 同步替换为上述喜欢总数，确保列表页 `jumpParams.likeCount` 与详情喜欢状态接口一致。

## 前端影响

- 小程序热玩项目详情页初始化时会读取喜欢状态。
- 点击喜欢按钮会先走登录守卫，再调用 `POST /api/bff/content/mini-program/ads/{id}/like`，用后端返回值刷新心形状态和人数。
- 首页热玩卡片、“查看全部”列表和详情页读取同一广告时，喜欢人数口径一致；用户已喜欢后列表不再比详情少 1。

## 验证

- 小程序 `yarn --ignore-engines typecheck` 通过。
- 后端 `mvn -q -pl hellokitty-park-common,hellokitty-park-menu-service,hellokitty-park-bff-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。
- 本次补充 `MiniProgramAdRuntimeRepositoryTest#visibleSlotAdsShouldExposeLiveLikeCountInJumpPath`，并通过 `mvn -q -pl hellokitty-park-menu-service -am -Dtest=MiniProgramAdRuntimeRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`。
- 本次通过 `mvn -q -pl hellokitty-park-menu-service -am -DskipTests compile`。
