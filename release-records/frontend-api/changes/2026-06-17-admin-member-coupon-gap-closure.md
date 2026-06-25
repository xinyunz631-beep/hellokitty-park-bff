# 管理后台会员补录和券实例操作缺口补齐

## 背景

- 前端 `hkp-admin` 最新提交把会员补录/线下开卡、券实例延期/冻结/解冻/退款返还、发券失败行真实导出列为后端缺口。
- 本次只改后端 `admin-config`，不改前端；所有新增接口均不返回 mock 数据。

## 接口变化

| 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/members/profiles/lookup` | `keyword?`, `memberNo?`, `phoneCountryCode?`, `phone?`, `cardNo?` | `ProfileLookupView` | 会员补录前置查询；命中返回会员方案、等级和卡资产摘要；未命中 `exists=false` |
| POST | `/api/admin-config/members/profiles` | `phone`, `phoneCountryCode?`, `cardNo?`, `memberSchemeId?`, `memberSchemeName?`, `levelCode?`, `joinStoreId?`, `joinStoreName?`, `sourceChannel?`, `operatorReason?`, `remark?`, `operator?` | `ProfileView` | 线下补录/开卡，真实写 `crm_member_profile` 和操作日志，重复会员返回业务错误 |
| GET | `/api/admin-config/members/stores` | `keyword?`, `storeType?` | `StoreOption[]` | 从已落库会员门店、商城自提门店、商城仓库枚举汇总；无数据返回空数组 |
| PATCH | `/api/admin-config/marketing/coupon-instances/{couponNo}/operation` | `operationType=void/expire/unlock/extend/freeze/unfreeze/refundReturn` 等 | `MarketingRecord` | 新增延期、冻结、解冻、人工退款返还；写入 `operationRecords`，退款返还写 `refundReturnStatus=returned` |
| POST | `/api/admin-config/marketing/issue-tasks/{id}/failures/export` | `operator?`, `filters?` | `MarketingRecord` | 基于真实失败行生成 CSV，返回 `exportTaskId/exportId/downloadUrl/filePath/objectKey/fileName/totalCount` |

## 数据库变化

- `crm_member_profile` 新增 `phone_country_code/member_scheme_id/member_scheme_name/primary_card_no`。
- `crm_member_coupon_instance.coupon_status` 约束新增 `FROZEN`，保留既有 `RETURNED`。
- 新增会员卡号和手机号查找索引，支撑补录查重。

## 前端影响

- 会员补录/线下开卡可以直接调用后端接口，不需要前端维护本地假开卡结果。
- 会员详情 `ProfileView` 新增 `phoneCountryCode/memberSchemeId/memberSchemeName/primaryCardNo`，旧字段保持兼容。
- 券实例操作按钮可按后端真实状态回显；不再需要把延期/冻结/退款返还显示成已提交但后端无状态。
- 发券失败导出现在有真实 CSV 下载链接。

## 验证

- 本地 `admin-config` 编译通过：
  `JAVA_HOME=/Users/zhangxinyun/Library/Java/JavaVirtualMachines/openjdk-23.0.1/Contents/Home PATH="$JAVA_HOME/bin:$PATH" ~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- Jenkins 侧同级别测试编译通过并完成 UAT 发布：
  - 业务提交：`9474cca feat(admin-config): 补齐会员补录和券实例操作缺口`
  - 构建修复提交：`2245a86 test(admin-config): 修复营销仓储测试构造器`
  - 发布方式：服务器侧 Jenkins job shell fallback，构建标识 `codex-admin-config-2245a86`，发布模块 `admin-config`
  - 远端 workspace：`/opt/hellokitty-park/jenkins-workspaces/hellokitty-park-deploy` 当前提交 `2245a86`
  - 服务状态：`hellokitty-admin-config RUNNING`，`/api/admin-config/status` 返回 `200`，`data.status=UP`
- UAT 外网认证边界验证通过：
  - `GET /api/admin-config/members/profiles/lookup?phone=13800138000` 匿名返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - `GET /api/admin-config/members/stores` 匿名返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - `PATCH /api/admin-config/marketing/coupon-instances/COUPON_TEST/operation` 匿名返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## 未包含

- CRM 券实例与小程序 promotion 券资产完全同源仍需跨 `admin-config/promotion/order/bff` 继续做桥接，不在本次管理端缺口补齐提交里伪造。
