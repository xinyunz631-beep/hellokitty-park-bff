# BFF 会员状态和图片上传接口

## 背景

小程序登录和会员状态分开：`/mini-program/login` 只换取 BFF 自有 token，不代表已经成为会员。小程序前端需要通过 token 查询当前用户是否已有会员资料；如果没有返回会员信息，前端按未成为会员处理并拉起微信/支付宝手机号授权；如果返回会员基础信息和手机号，前端不要再次授权。同时补一个小程序图片上传接口，只返回图片 URL。

## 变更范围

| 接口 | 类型 | 鉴权 | 前端动作 |
| --- | --- | --- | --- |
| `GET /api/bff/auth/member/status` | 新增 | 登录 | 小程序登录后先查会员状态；`memberInfo=null` 时再拉起手机号授权 |
| `POST /api/bff/auth/mini-program/login` | 已有 | 公开 | 小程序登录入口，微信 code 或支付宝 authCode 换 BFF token |
| `POST /api/bff/auth/logout` | 已有 | 登录+签名 | 会员登出按钮调用本接口；当前小程序/BFF 登录态立即失效 |
| `POST /api/bff/files/images` | 新增 | 登录 | `multipart/form-data` 上传图片，part 名称 `file` |

## 响应规则

- `GET /api/bff/auth/member/status` 返回 `MiniProgramMemberStatusResponse`。
- `memberInfo == null`：表示当前 token 没有查询到带手机号的会员资料，前端按未成为会员处理。
- `memberInfo != null`：表示当前小程序登录态已关联会员资料，`memberInfo.phone` 有值，前端不要再次拉起手机号授权。
- 会员状态响应不包含 `memberNo/memberId/openId/externalUserId/支付宝 userId`。
- 图片上传响应只返回 `{ "imageUrl": "https://..." }`，不返回对象键、服务端文件名、hash 等内部信息。

## 签名规则

- `GET /api/bff/auth/member/status`：登录即可，不需要签名。
- `POST /api/bff/files/images`：登录即可，不需要签名；仍校验 token、文件大小和图片内容类型。
- `POST /api/bff/auth/logout`：登录+签名；会员登出按钮调用它，服务端失效当前 accessToken，可选同步失效 refreshToken。
- 其它 BFF 非公开写接口仍需要 BFF 签名 Header。

## 验证

- 本地执行 `mvn -q -pl hellokitty-park-bff-service,hellokitty-park-member-service -am test` 通过。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 member、BFF；member `8083/actuator/health` 和 BFF `/bff/actuator/health` 均返回 200 `UP`。
- UAT 匿名 `GET /api/bff/auth/member/status` 返回 `401 AUTH_TOKEN_MISSING`。
- UAT 匿名 `POST /api/bff/files/images` 返回 `401 AUTH_TOKEN_MISSING`。
- UAT 使用短期测试 token 验证：`GET /api/bff/auth/member/status` 返回 200，`memberInfo` 含手机号且不含会员 ID/openId；`POST /api/bff/files/images` 不带签名 Header 也返回 200 和 `imageUrl`。
- UAT 验证用测试会员档案和 Redis token/cache 已清理。
