# BFF 小程序接口安全时序图

本文档描述微信、支付宝小程序接入 BFF 的登录、JWT 鉴权、Redis 刷新令牌和高风险接口签名流程。

## 小程序登录与安全调用

![小程序登录与安全调用时序图](images/bff-mini-program-login-security-sequence.png)

图片文件：

- PNG: `docs/images/bff-mini-program-login-security-sequence.png`
- SVG: `docs/images/bff-mini-program-login-security-sequence.svg`
- Mermaid 源文件: `docs/diagrams/bff-mini-program-login-security-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户
    participant MP as 小程序端<br/>微信/支付宝
    participant BFF as hellokitty-park-bff-service<br/>AuthController
    participant WX as 微信官方接口<br/>code2Session
    participant ALI as 支付宝官方接口<br/>oauth token
    participant REDIS as Redis
    participant SEC as BFF 安全过滤链<br/>JWT + HMAC
    participant SVC as 内部业务服务<br/>order/member/pay/...

    U->>MP: 打开小程序并授权登录

    alt 微信小程序登录
        MP->>MP: wx.login() 获取临时 code
        MP->>BFF: POST /api/bff/auth/mini-program/login<br/>platform=WECHAT, code
        BFF->>WX: code2Session(appId, secret, code)
        WX-->>BFF: openid, unionid, session_key
    else 支付宝小程序登录
        MP->>MP: my.getAuthCode() 获取 authCode
        MP->>BFF: POST /api/bff/auth/mini-program/login<br/>platform=ALIPAY, code=authCode
        BFF->>ALI: alipay.system.oauth.token(appId, privateKey, authCode)
        ALI-->>BFF: user_id/open_id
    end

    BFF->>BFF: 生成内部 subject<br/>签发短期 accessToken(JWT)
    BFF->>BFF: 生成 refreshToken 和 signSecret
    BFF->>REDIS: 保存 refreshToken 摘要与会话信息
    BFF->>REDIS: 保存 accessToken.jti 对应的 signSecret
    BFF-->>MP: 返回 accessToken、refreshToken、signSecret

    MP->>BFF: GET /api/bff/modules<br/>Authorization: Bearer accessToken
    BFF->>SEC: JwtAuthenticationFilter 校验 JWT
    SEC->>REDIS: 检查 accessToken.jti 是否已登出
    REDIS-->>SEC: 未登出
    SEC-->>BFF: 写入当前登录用户
    BFF->>SVC: Feign 调用内部服务
    SVC-->>BFF: 返回业务数据
    BFF-->>MP: 返回聚合结果

    opt 高风险写接口，例如下单、支付、退款、修改会员资料
        MP->>MP: 计算 bodySha256
        MP->>MP: 使用 signSecret 生成 HMAC-SHA256 签名
        MP->>BFF: POST/PUT/PATCH/DELETE /api/bff/**<br/>Authorization + X-Timestamp + X-Nonce + X-Body-Sha256 + X-Signature
        BFF->>SEC: JwtAuthenticationFilter 校验 JWT
        SEC->>REDIS: 检查 accessToken.jti 黑名单
        REDIS-->>SEC: 未登出
        BFF->>SEC: ApiSignatureFilter 校验签名
        SEC->>SEC: 校验 timestamp 是否在时间窗口内
        SEC->>SEC: 校验请求体 SHA-256 摘要
        SEC->>REDIS: 读取 accessToken.jti 对应的 signSecret
        REDIS-->>SEC: 返回 signSecret
        SEC->>SEC: 重算 HMAC-SHA256 并比对 X-Signature
        SEC->>REDIS: 写入 nonce 防重放
        REDIS-->>SEC: nonce 写入成功
        BFF->>SVC: Feign 调用内部业务服务
        SVC-->>BFF: 返回处理结果
        BFF-->>MP: 返回业务响应
    end
```

## Token 刷新与登出

![Token 刷新与登出时序图](images/bff-mini-program-token-refresh-logout-sequence.png)

图片文件：

- PNG: `docs/images/bff-mini-program-token-refresh-logout-sequence.png`
- SVG: `docs/images/bff-mini-program-token-refresh-logout-sequence.svg`
- Mermaid 源文件: `docs/diagrams/bff-mini-program-token-refresh-logout-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序端
    participant BFF as hellokitty-park-bff-service<br/>AuthController
    participant REDIS as Redis
    participant SEC as BFF 安全过滤链

    MP->>BFF: POST /api/bff/auth/refresh<br/>refreshToken
    BFF->>REDIS: 查询 refreshToken 摘要
    REDIS-->>BFF: 返回会话信息
    BFF->>REDIS: 删除旧 refreshToken
    BFF->>BFF: 签发新 accessToken
    BFF->>BFF: 生成新 refreshToken 和新 signSecret
    BFF->>REDIS: 保存新 refreshToken 摘要与会话信息
    BFF->>REDIS: 保存新 accessToken.jti 对应的 signSecret
    BFF-->>MP: 返回新的 accessToken、refreshToken、signSecret

    MP->>BFF: POST /api/bff/auth/logout<br/>Authorization: Bearer accessToken
    BFF->>SEC: 校验 accessToken
    SEC-->>BFF: 返回当前登录用户
    BFF->>REDIS: 删除 refreshToken
    BFF->>REDIS: 删除 signSecret
    BFF->>REDIS: 写入 accessToken.jti 黑名单直到 token 过期
    BFF-->>MP: 登出成功
```

## 高风险接口签名原文

客户端和 BFF 使用同一段签名原文：

```text
METHOD
PATH
QUERY
TIMESTAMP
NONCE
BODY_SHA256
```

示例：

```text
POST
/api/bff/order/submit
couponId=1001
1714123456000
5f9f7f3b9f1d4a2c
2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824
```

签名算法：

```text
X-Signature = Base64UrlNoPadding(HMAC-SHA256(signSecret, signingText))
```
