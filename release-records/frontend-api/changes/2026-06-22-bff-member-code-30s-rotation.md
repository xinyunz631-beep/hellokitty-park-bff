# 小程序会员码改为 30 秒动态展示令牌

日期：2026-06-22

## 背景

- 小程序会员码页当前每 30 秒会重新请求 `GET /api/bff/crm/member-code`，但后端此前仍返回 15 分钟缓存的静态 `HKP_MEMBER:*` 内容，页面看起来不会换码。
- 管理后台会员码历史契约已经使用 `MEMBER_CODE_TOKEN:*` 展示令牌，本次把小程序会员码运行时语义对齐到同一令牌族，并按 30 秒时间片轮换。

## 本次修复

| 接口 | 修复前 | 修复后 |
| --- | --- | --- |
| `GET /api/bff/crm/member-code` | `qrContent` 为静态 `HKP_MEMBER:{memberNo}`，Redis 缓存 15 分钟；前端 30 秒轮询也拿到同一张码 | `qrContent` 改为 `MEMBER_CODE_TOKEN:*` 动态展示令牌，按 30 秒时间片轮换；`updatedAt` 改为当前时间片起点；会员码缓存缩短到当前时间片窗口，并兼容清理旧静态缓存命中 |

## 后端落点

- `hellokitty-park-member-service/src/main/java/com/example/hellokitty/member/repository/CrmMemberRepository.java`
- `hellokitty-park-member-service/src/test/java/com/example/hellokitty/member/repository/CrmMemberRepositoryTest.java`
- `release-records/frontend-api/mini-program-api.md`

## 前端影响

- 小程序会员码页继续只消费 `qrContent` 绘制二维码，无需改前端请求形态。
- 如果前端页面有“30 秒刷新会员码”的产品预期，现在能在同一页内看到二维码正文和 `updatedAt` 随时间片变化。
- `legacyBound=false` 时仍会返回当前会员码内容；“老会员需要绑定”提示不再等价于二维码静态不刷新。

## 验证

- `~/.local/bin/mvn -pl hellokitty-park-member-service -am -DskipTests compile`
- `~/.local/bin/mvn -pl hellokitty-park-member-service -am -Dtest=CrmMemberRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`

## UAT 发布结果

- 已提交 `5631382` 并通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-member-code-rotation-5631382` 发布 `member`。
- 外部 `GET /bff/actuator/health` 返回 `200 UP`，`traceId=712aa82b964441a2bba500a46b8e9595`。
- 外部匿名 `GET /api/bff/crm/member-code?cacheBuster=1782135560660` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=b1611c5544f84303a7e8755acb8c8f5a`。
- UAT 内部 `member-service` 烟雾验证：
  - 第 1 次 `POST /api/member/crm/member-code` 返回 `qrContent=MEMBER_CODE_TOKEN:451c6ef0-0dab-3041-a9ae-8e3d28246f36`、`updatedAt=2026-06-22T21:54:00+08:00`
  - 第 2 次在 31 秒后返回 `qrContent=MEMBER_CODE_TOKEN:64d6bdd7-2012-3240-a9b1-01250af996d3`、`updatedAt=2026-06-22T21:54:30+08:00`
  - 证明二维码正文和时间片都已按 30 秒轮换
