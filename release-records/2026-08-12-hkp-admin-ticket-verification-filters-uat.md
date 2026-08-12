# hkp-admin 核销筛选与订单查询布局 UAT 发布

## 发布范围

- 环境：UAT
- 前端仓库：`hkp-admin`，分支 `uat`，提交 `cd01992`
- 后端契约仓库：`hellokitty-park-bff`，分支 `uat`，提交 `3e7116f1`（已推送并发布 `admin-config`）
- 前端产物：`/opt/hellokitty-park/static/hkp-admin/releases/28-manual-cd01992`
- 当前软链接：`/opt/hellokitty-park/static/hkp-admin/current`
- 后端产物：`/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar`
- 后端产物 SHA-256：`f283d3e60791e12be9e6d2b4750321fca6a271ab8d40a4231581c95af6a08669`

## 本次变更

- 核销记录页新增门票类型、核销时间筛选，前端查询和导出均透传同一条件。
- 票务核销接口契约新增 `productType/startAt/endAt`，按商品类型和核销操作时间过滤。
- 订单查询时间范围收回单列栅格，避免查询按钮因日期字段双倍占位换行。
- 订单财务、对账和核销页面保留既有图标化及展示收口调整。

## 验证证据

- `npm run typecheck`：通过。
- `npm run check:routes`：通过。
- `npm run build`：通过，生成 `umi.89e6d82e.js`、`p__ticket__verifications.d3058029.async.js`。
- admin-config `mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。
- admin-config 定向测试因工作区既有测试基线缺少 `Shenda*`、`InternalMiniProgramTicketController` 等类及未同步的会员 Mapper 测试签名，停在 testCompile，未进入本次用例执行。
- dist 包 SHA-256：`9418b4fa8e8ee7cb600e505c275881fe83fb524faad519c4ace337eff752c632`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/admin/`：HTTP 200。
- 外网资源：`umi.374babd0.css`、`preload_helper.5467fcfe.js`、`umi.89e6d82e.js`、`p__ticket__verifications.d3058029.async.js` 均 HTTP 200。
- 服务器 `nginx -t`：通过并已 reload；当前软链接解析到 `28-manual-cd01992`。
- 后端按 Java 21 打包：`mvn -q -DskipTests -Dcode.quality.skip=true -Djava.version=21 -pl hellokitty-park-admin-config-service -am clean package`，产物 class major version `65`。
- 后端服务器 `hellokitty-admin-config`：Supervisor 状态 `RUNNING`，`GET http://127.0.0.1:8086/actuator/health` 返回 `200` 且状态 `UP`。
- 外网 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status`：HTTP 200，模块状态 `UP`。
- 外网未携带控制台令牌访问核销接口：HTTP 401 `ADMIN_AUTH_TOKEN_MISSING`，证明路由和鉴权边界已生效。

## 回滚

如需回滚，将 `current` 切回 `/opt/hellokitty-park/static/hkp-admin/releases/27-manual-7c491836`，再执行 `nginx -t && systemctl reload nginx`。

后端回滚：将 `/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar.bak.20260812-uat-3e7116f1` 覆盖回当前 jar 后执行 `sudo supervisorctl restart hellokitty-admin-config`，再复核健康检查。
