# 管理端导出文件名和表头可读性修复

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：导出文件体验修复 / 操作人口径补齐 / 无新增路径
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

UAT 订单明细导出文件出现两个运营不可读问题：

- Excel/CSV 首行直接输出 `orderNo/businessType/frontendOrderStatus` 等内部字段 key。
- NG 静态下载文件名在任务号后追加 32 位随机 ID，例如 `REC-...-b1901d63b67040a0a95010b9e466bda9.xlsx`。

同时会员档案导出从会员自身入口创建时，未使用控制台登录态补操作人，导致创建人可能落为 `system`。

下载中心和订单导出列表还存在任务字段不完整问题：会员导出任务聚合时 `totalCount` 被固定为 0，订单导出任务没有返回 `totalCount/progress`，后台异步任务遇到 `Error` 类异常时可能停在 `processing` 且不写失败原因。

## 本次修复

- 订单明细和财务对账导出内部仍按 `columns` key 取值，但文件首行改为中文表头，例如：
  - `orderNo` -> `订单号`
  - `frontendOrderStatus` -> `订单状态`
  - `paidAmountCent` -> `实付金额(分)`
- 统一导出静态文件存储不再默认追加 32 位随机 UUID；正常生成文件名形如：
  - `REC-20260626221212-01220DDF.xlsx`
  - `MEM-20260626222412-27A62812.xlsx`
  - 如极端同名冲突，仅追加短序号 `-2/-3`。
- `/api/admin-config/members/profiles/export` 和 `/api/admin-config/members/exports` 创建任务时，后端固定读取控制台登录态写入 `operator=账号编号/登录名`，前端传入的 `operator` 不再作为创建人口径来源。
- `/api/admin-config/orders/reconciliation/export` 创建任务时同样以后端控制台登录态覆盖 `operator`，不再使用前端传入的 `当前用户`。
- 会员导出和订单导出任务新增/回填 `totalCount`，列表响应新增稳定 `progress`（`queued=0`、`processing=50`、`finished=100`、`failed=0`）。
- 会员/订单导出异步任务执行失败时兜底捕获 `Throwable`，写入 `status=failed/failureReason` 并输出包含 `taskId` 的错误日志，避免任务长期停在 `processing`。

## 前端影响

- 前端无需改接口路径、请求字段或下载方式。
- 订单导出下载后的文件首行会显示中文表头。
- 通过 `downloadUrl` 下载的文件名不再带额外 32 位随机 ID。
- 会员导出创建人会按登录态显示，前端无需继续传 `operator`。
- 下载中心和订单导出任务接口可直接读取 `totalCount/progress`；订单导出页如需展示“数据量/进度”，前端只需加列，不需要新增接口。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`
  - `git diff --check`
  - 定向测试命令进入 `testCompile` 后仍被仓库既有旧测试缺类/旧签名阻断，阻断项包括 `InternalMiniProgramTicketControllerTest`、`CouponVerificationServiceTest`、`TicketAdminRepositoryTest`、`AdminConsoleSecurityPropertiesTest` 和旧 `MemberAdminRepositoryTest` 参数签名，不是本次主代码编译失败。
- UAT 验证建议：
  - 登录态创建订单明细导出，完成后下载文件，确认文件名为 `REC-*.xlsx/csv` 且无额外 32 位尾巴。
  - 打开文件确认首行是中文表头。
  - 登录态从会员档案页创建导出任务，确认下载中心创建人为 `ACC_ADMIN_UAT/admin` 这类账号编号/登录名，不再是 `system`。
  - 创建会员/订单导出任务，确认列表返回 `totalCount` 为匹配数量，`processing` 时 `progress=50`，完成后 `progress=100`。
