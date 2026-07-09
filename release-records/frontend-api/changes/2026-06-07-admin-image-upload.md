# 管理后台图片上传接口新增

## 基本信息

- 日期：2026-06-07
- 分支：`uat`
- 提交：`d3e171f feat(admin-config): 新增管理平台图片上传接口`
- 发布环境：UAT
- 影响端：后端管理平台
- 变更类型：新增接口、权限数据

## 变更摘要

新增管理平台统一图片上传接口，文件写入现有 Nginx `/ng/` 静态目录，前端无需再手工填写外部图片地址。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/files/images` | 无统一上传接口 | 登录后可上传 JPEG、PNG、GIF、WebP，最大 10MB | 使用 `multipart/form-data` 上传，成功后将响应 `url` 回填图片字段 |

## 请求变化

- 新增字段：multipart 文件字段 `file`
- 删除字段：无
- 必填变化：`file` 必填且内容不能为空
- Header/鉴权变化：必须携带 `Authorization: Bearer <accessToken>`，无需小程序签名 Header
- 权限变化：新增 `API_ADMIN_FILE_IMAGE_UPLOAD`；超级管理员及拥有相关内容写权限的角色自动获得

请求示例：

```bash
curl -X POST \
  -H 'Authorization: Bearer <accessToken>' \
  -F 'file=@banner.png' \
  'https://hellokitty-uat.yoursite.xin/api/admin-config/files/images'
```

## 响应变化

- 新增字段：`storageType`、`objectKey`、`fileName`、`originalName`、`url`、`contentType`、`size`、`sha256`
- 删除字段：无
- 业务码/错误码：新增 `ADMIN_FILE_EMPTY`、`ADMIN_FILE_TOO_LARGE`、`ADMIN_FILE_TYPE_NOT_ALLOWED`、`ADMIN_FILE_STORAGE_ERROR`
- 数据行为：文件按日期目录和随机名保存，原始文件名不会作为服务器路径

成功响应 `data` 示例：

```json
{
  "storageType": "LOCAL",
  "objectKey": "2026/06/07/6d7e6c57aab84bbca6d215de8d85acb1.jpg",
  "fileName": "6d7e6c57aab84bbca6d215de8d85acb1.jpg",
  "originalName": "banner.jpg",
  "url": "https://hellokitty-uat.yoursite.xin/ng/2026/06/07/6d7e6c57aab84bbca6d215de8d85acb1.jpg",
  "contentType": "image/jpeg",
  "size": 35481,
  "sha256": "64位十六进制摘要"
}
```

## 前端改造

- 是否需要改造：是
- 改造点：CMS 资源位、购票列表和 CRM 图片字段增加上传按钮；上传成功后保存响应 `url`
- 兼容策略：原有手工输入图片 URL 仍可保留，上传接口是新增能力

## 安全与存储

- 服务端按文件魔数识别类型，不信任扩展名和客户端声明的 MIME。
- 仅允许 JPEG、PNG、GIF、WebP，不允许 SVG、HTML、脚本和可执行文件。
- 单文件和单请求分别限制为 10MB、11MB。
- UAT 存储目录为 `/opt/hellokitty-park/static/ng`，公开路径为 `https://hellokitty-uat.yoursite.xin/ng/`。
- 当前单机部署继续使用本地目录；接口响应保留 `storageType` 和 `objectKey`，后续可平滑迁移 S3/MinIO。

## 验证记录

- 本地：Java 21 清洁工作树打包通过；模块共 4 个测试通过，其中上传服务测试 3 个
- Jenkins：`hellokitty-park-deploy #19`，分支 `uat`，模块 `admin-config`，结果 `SUCCESS`
- Nginx：已配置 `/api/admin-config/` 同源代理到 `127.0.0.1:8086`，配置检查通过并 reload
- 匿名上传：HTTP 401，业务码 `ADMIN_AUTH_TOKEN_MISSING`
- 登录上传：HTTP 200，返回 `storageType=LOCAL`、日期对象键、完整 HTTPS URL 和 64 位 SHA-256
- 静态回读：公开 URL 返回 HTTP 200、`image/png`，下载内容 SHA-256 与源文件一致
- 非法类型：文本文件返回 HTTP 400，业务码 `ADMIN_FILE_TYPE_NOT_ALLOWED`
- 清理：UAT 验证图片已从静态目录删除
