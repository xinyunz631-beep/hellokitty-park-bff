# 管理端导出下载长期保留

- 日期：2026-11-10
- 影响端：后端管理平台、hkp-admin
- 类型：导出文件保留策略调整 / 历史任务恢复
- 后端模块：`hellokitty-park-admin-config-service`

## 变更

- 会员、营销券和统一下载中心的新完成导出任务不再写入 7 天过期时间，`expiresAt` 返回 `null`，状态保持 `finished`。
- 下载中心继续支持尚未恢复的历史过期记录；已验证文件仍在静态存储中的历史任务清除过期时间，恢复下载。
- 新增 `V128__make_admin_export_downloads_permanent.sql`，部署时仅恢复已检查且 HTTP 200 的 20 个历史文件任务。临时目录中的文件不自动标记为可下载。
- 生产数据已回填：统一导出 9 条、营销券导出 11 条；20 个文件地址返回 HTTP 200。另有 2 条早期临时目录记录保持过期。

## 前端影响

- 不改请求路径、参数或下载方式。
- 完成任务的 `expiresAt` 将为 `null`；可用历史任务由 `expired` 恢复为 `finished`，下载按钮可用。
- 文件不可用的旧任务仍显示为过期，避免出现可下载但文件不存在的状态。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile` 通过；`git diff --check` 通过。按任务范围未运行测试。
- 生产数据验证：历史文件静态 URL HEAD 检查 20/20 返回 HTTP 200；回填后 20 条记录的过期时间均为空。
- 发布后建议新建会员导出、营销券导出和通用导出任务，确认 `expiresAt=null`，并在后续日期从下载中心重新下载。
