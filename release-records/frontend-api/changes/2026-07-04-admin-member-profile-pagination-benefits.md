# 管理端会员详情子表分页与权益记录补齐

## 背景

会员档案详情抽屉中券与券包、交易记录、等级异动、成长值记录、积分记录、权益记录均一次性跟随详情接口返回，页面没有分页。会员数据量增长后，详情接口和前端抽屉都会变重。

同时生产验证发现：

- 新注册会员没有初始等级异动记录。
- 会员权益记录口径只读取真实领取记录，当前等级自动权益没有在详情中体现。
- 领券中心分组文案仍是旧口径，缺少 `会员专享 / K币兑换 / 券码兑换`。
- 默认会员方案中仍有 UAT 测试文案。

## 变更

### 后端

新增会员详情子表分页接口，均保持 `current/pageSize` 分页参数：

| 方法 | Path | 用途 |
| --- | --- | --- |
| GET | `/api/admin-config/members/profiles/{memberNo}/coupon-holdings` | 会员券记录分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/coupon-packages` | 会员券包记录分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/transactions` | 会员交易记录分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/level-changes` | 会员等级异动分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/growth-records` | 会员成长值记录分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/points-records` | 会员积分记录分页 |
| GET | `/api/admin-config/members/profiles/{memberNo}/benefit-records` | 会员权益记录分页 |

其他行为：

- `GET /api/admin-config/members/profiles/{memberNo}` 仍保留各子表首屏数据，首屏默认最多 20 条，前端可继续兼容旧展示。
- 新注册会员创建档案时同步写入 `adjustLevel` 初始等级记录。
- 历史会员通过 Flyway 迁移补齐初始等级记录。
- 会员权益记录在真实领取记录为空时，按当前会员等级补充“等级自动权益”展示，避免中级/高级/初级会员详情权益为空。
- Flyway 初始化领券中心分组文案为 `会员专享 / K币兑换 / 券码兑换`，并补充券码兑换入口配置。
- Flyway 补齐初级/中级/高级购物和美食折扣权益，并关联到等级规则。
- 默认会员方案文案去除 UAT 测试标识，积分联动默认 `1x`。

### 前端

- 会员详情抽屉的券、券包、交易、等级异动、成长值、积分、权益记录表格改为分页查询。
- 会员列表、详情头像增加默认 HelloKitty 标识，图片统一 `object-fit`，避免头像变形。
- 前端调用新增分页接口；旧详情接口中的首屏数据仍作为第一页初始数据使用。

## 兼容说明

- 新分页接口为增量新增，不删除旧字段。
- 详情接口保留原数组字段，但后续大数据会员应以分页接口为准。
- 权益记录新增的“等级自动权益”不是领取流水，`claimMode` 兜底为 `levelBenefit`，用于解释当前等级可享折扣权益。

## 2026-07-04 追补

- 会员等级异动记录 `cardNo` 增加主卡号/会员号兜底，历史初始化等级记录不再显示 `-`。
- 会员权益记录补充 `benefitDisplay/benefitSummaryDisplay/validityDisplay`，等级自动权益展示当前折扣或权益份数；没有截止日期和领取后有效天数时显示 `长期有效`。
- 年卡会员成长方案、亲子家庭会员方案在 V87 中软删除下线；默认会员方案摘要去除中间圆点拼接。
- 领券中心分组统一为 `会员专享 / K币兑换 / 券码兑换`；旧 `recommend` 迁移为 `memberOnly`，运行态仍兼容旧请求并按 `memberOnly` 查询。

## 验证

- Flyway dry-run：生产库事务内执行 `V86__complete_member_profile_pagination_and_benefits.sql`，20.98 秒完成，回填预估 `490122` 条初始等级记录，最终 `ROLLBACK`。
- 后端编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- SQL 规范：触达 Java 文件 `JdbcTemplate/@Select/SELECT/INSERT/...` 扫描无业务 SQL 命中。
- 前端类型检查：`corepack yarn --ignore-engines typecheck` 通过；本机 Node 版本高于项目声明范围，故使用 `--ignore-engines`。
- 追补验证：`admin-config,promotion,bff -am -DskipTests compile`、hkp-admin `corepack yarn --ignore-engines typecheck` 通过；生产库事务 dry-run 执行 V87 命中会员方案 2 条、默认方案 1 条、券模板 11 条、领券活动 2 条并回滚。

## 发布

已发布：

- 后端：`hellokitty-park-admin-config-service`，生产 `prod@964bb70`，服务器侧 Jenkins job shell fallback 构建号 `hkp-member-profile-20260704-4a1c072`。
- 数据库：生产事务执行 `V86__complete_member_profile_pagination_and_benefits.sql`，`COMMIT` 后补齐 `490122` 条初始等级记录。
- 前端：`hkp-admin@feature/admin-business-platform`，提交 `125f430`，服务器侧 Jenkins job shell fallback 构建号 `hkp-admin-member-profile-20260704-125f430`。

发布后验证：

- `https://ty.hellokittypark.cn/api/admin-config/status` 返回 `200`，`status=UP`。
- `13451896732` 当前会员号 `1260701000000261`：
  - `/benefit-records?current=1&pageSize=10` 返回 `total=4`，包含 `BENEFIT_L1_SHOPPING` 等等级自动权益。
  - `/level-changes?current=1&pageSize=10` 返回 `total=1`，包含 `initialLevel` 初始等级记录。
  - `/transactions?current=1&pageSize=5` 返回 `total=117`，首条交易含 `cardNo=1260701000000261`、`typeDisplay=门票`、`sourceDisplay=微信小程序`、`payMethodDisplay=微信支付`、`statusDisplay=成功`。
  - `/points-records?current=1&pageSize=5` 返回 `total=24`，首条积分记录含 `cardNo=1260701000000261`、`sourceDisplay=门票订单`、`transactionTypeDisplay=门票订单`。
- `https://ty.hellokittypark.cn/admin/` 返回 `200`，首页引用 `/admin/umi.5e6ad2b4.js` 和 `/admin/umi.0262fedb.css`。
