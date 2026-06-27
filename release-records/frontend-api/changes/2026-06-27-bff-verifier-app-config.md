# BFF 核券系统 APK 更新配置接口

## 基本信息

- 日期：2026-06-27
- 分支：uat -> prod
- 提交：6de4063, 2f06025
- 发布环境：UAT / 生产待发布
- 影响端：核券系统 APK
- 变更类型：新增 / 鉴权变更 / 行为变更

## 变更摘要

新增核券系统 APK 在线更新配置接口，APK 可免登录查询最新版本、下载地址和运行时 BFF 服务地址。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/verifier/app/config` | 未放行，线上返回 `401 AUTH_TOKEN_MISSING` | 免登录返回 APK 更新配置 | APK 进入“我的”页自动检查，点击“检查更新”手动检查 |

## 请求变化

- 新增字段：`versionCode`、`versionName`、`deviceNo` 作为查询参数。
- 删除字段：无。
- 必填变化：查询参数均兼容可空，当前响应由后端配置决定。
- Header/鉴权变化：该接口加入 BFF public paths，不要求 Bearer Token。

## 响应变化

成功响应 `data`：

```json
{
  "apiBaseUrl": "https://hellokitty-uat.yoursite.xin/",
  "latestVersionCode": 4,
  "latestVersionName": "0.3.1",
  "apkUrl": "https://hellokitty-uat.yoursite.xin/ng/hkp-verifier/apk/hkp-verifier-v0.3.1-release-signed.apk",
  "forceUpdate": false,
  "releaseNotes": "进入核销页默认打开扫码器，保留手工输入能力。"
}
```

- 新增字段：`apiBaseUrl`、`latestVersionCode`、`latestVersionName`、`apkUrl`、`forceUpdate`、`releaseNotes`。
- 删除字段：无。
- 业务码/错误码：成功走统一 `ApiResponse.ok`；异常沿用 BFF 通用错误处理。
- 数据行为：返回值由 `hellokitty.bff.verifier-app.*` 配置控制，可通过 Nacos/env 覆盖。

## 前端改造

- 是否需要改造：APK 已改造。
- 改造点：APK 根据 `latestVersionCode` 和 `apkUrl` 判断是否提示更新；保存 `apiBaseUrl` 后用于后续核销接口。
- 兼容策略：旧 APK 不调用该接口；新 APK 接口失败时自动检查静默失败，手动检查展示错误。

## 验证记录

- 环境：本地编译、生产静态文件。
- 请求：`GET /api/bff/verifier/app/config?versionCode=2&versionName=0.2.0&deviceNo=CODEx-SMOKE`
- 结果：当前 UAT 入口和两台 BFF host 已能免登录返回配置，但运行中服务仍返回 `latestVersionCode=3` / `latestVersionName=0.3.0`；待发布 BFF 后应返回上述 `0.3.1` 配置。
- 备注：APK signed 包已放置到 `/ng/hkp-verifier/apk/hkp-verifier-v0.3.1-release-signed.apk`，SHA-256 为 `d493c5f7385e0f81dc049f345227253cc8bac94fb3528ccdaa5a39c30a3f59f2`，外网 `HEAD` 返回 `200 OK`，Range 下载返回 `206`。
