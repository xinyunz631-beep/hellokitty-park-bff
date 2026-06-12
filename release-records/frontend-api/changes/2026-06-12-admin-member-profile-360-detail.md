# admin-config 会员档案 360 详情真实读取

- 日期：2026-06-12
- 影响端：后端管理平台
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

`GET /api/admin-config/members/profiles/{memberNo}` 之前已有路径，但响应中的会员 360 子表仍主要为空数组，更像会员列表详情回显。本次保持路径和 `ProfileView` 契约不变，补齐详情接口真实读取：

- `couponHoldings`：读取 `crm_member_coupon_instance`，返回券实例、券码、模板、状态、批次/发券任务、领取/核销时间和业务单号。
- `couponPackages`：基于会员券实例按券包/发券任务聚合，返回券包编号、名称、适用范围、状态和来源活动。
- `pointsRecords`：读取 `admin_member_growth_record` 的该会员成长/积分流水。
- `levelChangeRecords`、`freezeRecords`、`phoneChangeRecords`：读取 `admin_member_profile_operation_log` 的等级、冻结、手机号变更操作日志。
- `cardAssets`：基于 `crm_member_profile` 的余额字段返回会员余额汇总资产；无余额时返回空数组。
- `riskRecords`：基于 `risk_flags` 和 `blacklist_flag` 返回当前风险标签。

## 前端影响

- 前端可以继续调用 `/admin-config/members/profiles/{memberNo}`，无需改路径。
- 会员详情 Drawer/360 子表可以开始依赖上述已落库字段，不再只拿空数组。
- 列表接口 `/api/admin-config/members/profiles` 仍保持轻量，只返回列表字段，不为每行加载 360 子表。
- `channelUsers`、`rightsCards`、`transactionRecords`、`benefitRecords` 当前仍为空数组：后端现有会员中心没有独立、安全可展示的数据源，本次不伪造。

## 安全边界

- `platform/appId/externalUserId` 仍返回脱敏占位，不暴露真实 `openId/externalUserId/memberId`。
- 会员券和操作日志不返回明文外部用户身份。
- 管理接口仍走控制台 `Authorization: Bearer <accessToken>` 和 `API_ADMIN_MEMBER_READ` 权限。

## 本地验证

- `xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/MemberAdminMapper.xml`：通过。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am test`：通过。输出包含 Mockito/ByteBuddy 动态 agent 的 JDK 未来兼容警告，以及补偿场景测试打印的深大异常栈；Maven 返回码为 0。

## 待前端确认

- `channelUsers` 是否需要后台展示渠道用户标识；如需要，需确认只展示脱敏值还是完全不返回。
- `rightsCards`、`benefitRecords` 是否继续沿用现有前端字段，还是切到营销/权益中心的新模型。
- `transactionRecords` 的真实来源是否接订单中心，避免会员详情直接读取订单/三方票务文件。
