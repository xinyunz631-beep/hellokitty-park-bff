# 管理端会员档案检索性能优化

## 背景

管理端会员档案列表 `GET /api/admin-config/members/profiles` 在输入完整手机号时，旧 SQL 对 `member_no/nick_name/phone` 同时使用 `%keyword%` 模糊匹配，无法稳定命中会员编号和手机号索引，UAT 上手机号检索响应慢。

## 变更

- `keyword` 为完整手机号时，后台使用 `phone = ?` 精确匹配。
- `keyword` 为编号形态时，后台使用 `member_no = ?` 精确匹配。
- 普通文本关键字仍对 `nick_name` 保留模糊匹配。
- 新增 `crm_member_profile(phone)` partial index，支撑不带 `phoneCountryCode` 的列表手机号检索。

## 前端影响

- 接口路径、请求参数和响应字段不变。
- 会员编号和完整手机号检索按精确匹配执行；昵称检索仍支持模糊匹配。
- 前端无需改代码。

## 验证

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
