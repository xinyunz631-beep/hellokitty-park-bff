# 小程序会员码主题图改为后台配置

## 背景

会员码页原先前端把背景图和顶部头图 `src` 留空，运行时显示为灰色占位。业务要求恢复 Hello Kitty Park 主题效果，并且后续通过后台配置维护。

## 变更

- 小程序前端继续调用既有广告聚合接口：`GET /api/bff/content/mini-program/ads?pagecode=member_code`。
- 新增后台广告页面配置 `member_code`，页面名称 `会员码`。
- 新增资源位：
  - `member_code_background`：会员码背景图。
  - `member_code_logo`：会员码顶部头图。
- 默认配置广告：
  - `MP_AD_member_code_background_default` -> `https://image.hellokittypark.cn/10000_kitty_theme_2ab24dff-c907-45bb-a3e3-7902b1227530.png`
  - `MP_AD_member_code_logo_default` -> `https://hellokitty-uat.yoursite.xin/ng/member-code/theme-logo-20260629.png`
- 后端新增迁移 `V72__seed_member_code_theme_config.sql`，用于后续环境自动补齐同一套页面、资源位和广告数据。

## 前端影响

- 会员码页读取 `member_code_background` 作为整页背景图。
- 会员码页读取 `member_code_logo` 作为卡片上方 Hello Kitty Park 头图。
- 会员码内容和二维码生成接口不变，仍来自 `GET /api/bff/crm/member-code`。

## 生产配置执行

- 生产静态目录新增文件：`/opt/hellokitty-park/static/ng/member-code/theme-logo-20260629.png`
- 公开 URL：`https://hellokitty-uat.yoursite.xin/ng/member-code/theme-logo-20260629.png`
- 素材 sha256：`fc9b014edb35f4d71a46c81349209272aacb4fe549851c01ec54dd7d50245d71`
- 生产 DB 变更前备份：`/tmp/hkp_member_code_theme_backup_20260629_1424.jsonl`，原记录 0 行。

## 验证

- 生产 PostgreSQL 回读 `admin_mini_program_ad_page.page_code=member_code`：`ENABLED`，`updated_by=系统管理员`。
- 生产 PostgreSQL 回读 `member_code_background/member_code_logo` 两个资源位：均 `ENABLED`，`updated_by=系统管理员`。
- 生产 PostgreSQL 回读两条默认广告：均 `ENABLED`，图片地址已写入，`updated_by=系统管理员`。
- 顶部头图 URL `https://hellokitty-uat.yoursite.xin/ng/member-code/theme-logo-20260629.png` 返回 `200 OK`。
- 背景图 URL `https://image.hellokittypark.cn/10000_kitty_theme_2ab24dff-c907-45bb-a3e3-7902b1227530.png` 返回 `200 OK`。
- 匿名访问后台内容配置接口返回 `401 ADMIN_AUTH_TOKEN_MISSING`，鉴权边界未放开。
