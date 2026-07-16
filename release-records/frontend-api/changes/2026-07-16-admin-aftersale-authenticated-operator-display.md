# 管理端售后审核人改为真实登录账号

## 影响范围

- 管理端：`hkp-admin`
- 后端模块：`hellokitty-park-admin-config-service`
- 接口：`PATCH /api/admin-config/orders/aftersales/{id}/audit`
- 查询：`GET /api/admin-config/orders/aftersales`

## 行为调整

- 人工审核售后时，后端从管理端 JWT 登录态取得 `accountNo/username`，强制覆盖请求中的 `operator`、`processor` 和前端上传的进度操作人。
- 售后详情中的系统操作人使用中文展示，同时保留对应代码字段：
  - `zhiyoubao-callback` -> `智游宝回调`
  - `order-service` -> `订单服务`
  - `mini-program` -> `小程序`
  - `system` -> `系统`
- `V100` 仅对能够通过成功操作审计日志唯一匹配的历史人工审核记录回填真实登录账号；`created_by=当前用户` 同步回填，`created_by=mini-program` 继续保留为小程序申请来源。

## 前端影响

- 请求路径和业务字段不变。
- 前端不再需要提交或兜底 `operator=当前用户`、`processor=mini-program`。
- `processor`、`reviewedBy`、`progress[].operator` 可直接展示；系统操作人代码分别保留在 `processorCode`、`reviewedByCode`、`operatorCode`。

## 发布验证

- `admin-config` 主代码编译通过。
- `V100` 在生产库事务中演练命中 11 条，更新后占位操作人归零，随后已回滚。
- 新增售后审核账号覆盖和系统操作人中文展示用例；模块既有无关测试源码失配，当前阻断 Maven `testCompile`。
- 发布 `admin-config`，启动时执行 `V100`。
- 使用非超级管理员账号审核一条售后，确认处理人和审核进度显示该登录账号。
- 查看智游宝自动退款售后，确认处理人显示“智游宝回调”。
