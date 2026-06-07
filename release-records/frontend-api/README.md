# 前端 API 协作目录

这个目录专门给前端小程序和后端管理平台同学查看接口清单、跟踪接口变更。

## 文件说明

| 文件 | 说明 |
| --- | --- |
| `mini-program-api.md` | 小程序前端当前需要调用的 BFF 接口全量清单 |
| `admin-platform-api.md` | 后端管理平台当前需要调用的后台配置接口全量清单 |
| `api-change-log.md` | 前端可见 API 变更总表 |
| `changes/` | 每次 API 变更的一条独立记录 |
| `changes/_TEMPLATE.md` | 新增 API 变更记录时复制使用的模板 |

## 维护规则

出现以下任一情况，都要更新这里：

- 新增、删除、重命名接口路径。
- 请求字段、响应字段、字段必填规则、字段含义发生变化。
- 鉴权、签名、权限、匿名访问范围发生变化。
- 错误码、状态码、业务码、分页规则、排序规则发生变化。
- 前端可见业务行为变化，例如接口不再返回某类数据、默认筛选条件变化。

更新方式：

1. 修改 `mini-program-api.md` 或 `admin-platform-api.md` 的全量清单。
2. 在 `changes/` 新增 `YYYY-MM-DD-<module>-<change>.md`。
3. 在 `api-change-log.md` 增加一行记录并链接到对应变更文件。
4. 写明前端影响、是否需要前端改造、验证方式和发布环境。

不要把 Token、密钥、Cookie、Jenkins 密码、用户隐私数据写入这里。

## 当前基线

- 基线日期：2026-06-07
- 代码分支：`uat`
- 小程序接口来源：`hellokitty-park-bff-service` Controller
- 管理端接口来源：`hellokitty-park-admin-config-service` Controller
