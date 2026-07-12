# POS 首次扫码会员码兼容期延长至 30 分钟

## 问题

- 小程序会员码仍按 30 秒轮换展示。
- 生产现场在 `13:31` 打开会员码、`13:39` 使用 POS 扫码时，旧的 3 分钟反查缓存已经失效，首次试算返回“会员码已过期”。

## 变更

- 动态会员码的展示和轮换周期保持 30 秒不变。
- 后端仅将动态码到会员身份的反查兼容期由 3 分钟延长至 30 分钟。
- POS 首次解析成功后继续使用响应中的稳定会员号完成试算、确认和退货，长交易流程不依赖动态码有效期。

## 涉及接口

- `POST /api/member/crm/member-code`
- `POST /api/member/crm/member-code/resolve`
- `POST /mobileapi/control/tryCalcOrder`

## 发布与验证

- 仅需重新发布 `member`。
- `CrmMemberRepositoryTest` 16 个用例通过，覆盖 30 分钟反查 TTL 和 Redis 写入时长。
