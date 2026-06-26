# 管理端导出任务 processing 恢复保护

- 日期：2026-06-27
- 影响端：后端管理平台、hkp-admin
- 类型：行为修复 / 卡死任务恢复 / 无新增路径
- 后端模块：hellokitty-park-admin-config-service

## 背景

导出任务进入 `processing` 后，如果 admin-config JVM 因发布重启或被强制终止，原线程无法再把任务更新为 `finished` 或 `failed`，前端下载任务列表会长期展示“生成中”。

## 本次修复

- admin-config 启动完成后自动扫描超时 `processing` 导出任务，并标记为 `failed`。
- admin-config 运行中每 5 分钟继续扫描一次，避免刚启动时未超过阈值的中断任务长期遗留。
- 默认只处理超过 10 分钟仍为 `processing` 且 `finished_at IS NULL` 的任务，可通过 `hellokitty.admin.export-task.processing-timeout-minutes` 调整。
- 覆盖会员导出、订单导出、营销券导出、三方券导出、通用下载中心导出 5 类任务表。
- 失败原因统一为“生产服务重启中断，任务已自动标记失败，请重新导出”。

## 前端影响

- 前端无需改路径、字段或判断逻辑。
- 卡死任务后续会从 `processing` 自动转为 `failed`，前端沿用现有失败态展示和重新导出入口。
- 正常导出任务的响应字段不变；`progress` / `progressPercent` 仍按既有规则返回。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：`admin-config -am compile` 通过；新增恢复服务测试先按 TDD 失败，再补实现。
- 测试限制：定向测试执行仍被仓库既有 testCompile 缺类/签名问题阻断，非本次新增错误。
- UAT/生产验证建议：发布后保留一条超时 `processing` 测试数据，等待启动恢复或定时恢复将其置为 `failed`，列表展示失败原因。
