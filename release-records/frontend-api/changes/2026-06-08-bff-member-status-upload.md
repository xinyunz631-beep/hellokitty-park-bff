# BFF 会员状态和图片上传接口

## 背景

小程序前端需要每次通过 token 查询当前用户是否已经是会员；如果没有返回会员信息，前端按非会员登录处理并拉起微信/支付宝手机号授权；如果返回会员基础信息和手机号，前端不要再次授权。同时补一个小程序图片上传接口，只返回图片 URL。

## 变更范围

| 接口 | 类型 | 鉴权 | 前端动作 |
| --- | --- | --- | --- |
| `GET /api/bff/auth/member/status` | 新增 | 登录 | 登录后先查会员状态；`memberInfo=null` 时再拉起手机号授权 |
| `POST /api/bff/auth/mini-program/login` | 已有 | 公开 | 会员/小程序登录入口，微信 code 或支付宝 authCode 换 BFF token |
| `POST /api/bff/auth/logout` | 已有 | 登录+签名 | 会员/小程序登出入口，当前 accessToken 立即失效 |
| `POST /api/bff/files/images` | 新增 | 登录 | `multipart/form-data` 上传图片，part 名称 `file` |

## 响应规则

- `GET /api/bff/auth/member/status` 返回 `MiniProgramMemberStatusResponse`。
- `memberInfo == null`：表示当前 token 没有查询到带手机号的会员资料，前端按非会员登录处理。
- `memberInfo != null`：表示已是会员登录，`memberInfo.phone` 有值，前端不要再次拉起手机号授权。
- 会员状态响应不包含 `memberNo/memberId/openId/externalUserId/支付宝 userId`。
- 图片上传响应只返回 `{ "imageUrl": "https://..." }`，不返回对象键、服务端文件名、hash 等内部信息。

## 签名规则

- `GET /api/bff/auth/member/status`：登录即可，不需要签名。
- `POST /api/bff/files/images`：登录即可，不需要签名；仍校验 token、文件大小和图片内容类型。
- 其它 BFF 非公开写接口仍需要 BFF 签名 Header。

## 验证

- 本地执行 `mvn -q -pl hellokitty-park-bff-service,hellokitty-park-member-service -am test` 通过。
- UAT 发布后需验证：BFF/member health；匿名会员状态 401；匿名上传 401；登录后会员状态返回脱敏字段；上传成功返回 `imageUrl`。
