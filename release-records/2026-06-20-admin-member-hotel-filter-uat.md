# UAT admin-config/promotion 与小程序酒店标签发布记录

## 发布时间

- 2026-06-20 00:16 CST 至 2026-06-20 00:24 CST

## 发布范围

- 后端分支：`uat`
- 后端发布提交：`c937798`
- 运行时关键提交：
  - `e3b4d3c perf(admin-config): 优化会员查询性能`
  - `5a2410a fix(multi): 对齐券模板领取后有效天数`
- 后端服务：
  - `hellokitty-park-admin-config-service`
  - `hellokitty-park-promotion-service`
- 小程序仓库：`hkp-mp`
- 小程序分支：`feature/hkp-mini-mall-commercial-flow`
- 小程序提交：`c9257ea fix(hotel): 映射筛选标签文案`
- 小程序上传版本：`0.3.1`

## 发布方式

- 后端通过 Jenkins job shell fallback 发布到 UAT。
- 小程序通过微信开发者工具 CLI 上传，AppID 为 `wx72b9e08ce45d3e79`。

## 验证结果

- `admin-config` 重启成功，进程 `hellokitty-admin-config` RUNNING，健康检查 `UP`。
- `promotion` 重启成功，进程 `hellokitty-promotion` RUNNING，健康检查 `UP`。
- `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200`，状态 `UP`。
- `GET https://hellokitty-uat.yoursite.xin/api/bff/hotels?page=1&size=20` 匿名访问返回 `401 AUTH_TOKEN_MISSING`，未再复现 `500`。
- 服务内直连 `GET http://127.0.0.1:8086/api/admin-config/mini-program/hotels?page=1&size=20` 返回 `200 OK`。
- 小程序上传成功，包体总大小 `1.7 MB`。

## 备注

- 本次后端使用 Jenkins job shell fallback 执行，原因是本机未配置 Jenkins Web/API 凭据；fallback 执行的是 Jenkins job 中维护的部署脚本。
- 微信开发者工具 CLI 初次上传前需要开启服务端口；本机已启用，实际监听端口为 `36604`。
