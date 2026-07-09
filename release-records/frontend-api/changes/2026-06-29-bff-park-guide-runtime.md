# 小程序园区导览公开适配接口

日期：2026-06-29

## 背景

票务“乐园导览”页需要读取后端导览信息。该页面不应复用登录态下的 `/api/bff/purchase/resources` 或 `/api/bff/cms/resources/**`，否则游客打开导览时会落到空态或被登录校验拦截。

## 涉及接口

| 方法 | Path | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/bff/content/mini-program/park-guide` | 公开 | 返回园区导览页面模型 |

响应 `data` 为 `ParkGuidePageView`：

```json
{
  "title": "乐园导览",
  "imageSrc": "https://example.com/park-guide.png",
  "description": "查看园区地图和服务分区。",
  "sections": [
    {
      "id": "CONTENT_parkGuide_family",
      "title": "乐园导览",
      "description": "快速查看吃住行游购娱服务分区",
      "imageSrc": "https://example.com/family.png",
      "targetType": "parkGuideArea",
      "targetValue": "family",
      "sortOrder": 1
    }
  ]
}
```

## 数据来源

`menu-service` 读取 `admin_system_config` 中已发布、启用、未删除且 `payload.resourceType=parkGuide` 的内容配置，并要求渠道包含 `miniProgram` 且在有效期内。

字段映射：

- 页面 `title` 固定为“乐园导览”。
- 页面 `imageSrc/description` 优先取 `placement=导览地图` 或自跳转 `/pkg-ticket/pages/park-guide/index` 的主地图记录；无主地图时再从服务分区兜底。
- `sections[]` 只返回服务分区、服务点或带业务 query 的导览入口，不返回主地图自身。
- 分区图片优先取 `mobileImageUrl`，其次 `imageUrl`、`coverImages[0].url`、`galleryImages[0].url`。
- 分区跳转默认 `targetType=parkGuideArea`，`targetValue` 优先取 `targetValue`，其次 `mapAreaCode`。
- 分区排序优先 `payload.sortOrder`，其次 `payload.priority`，再兜底配置表 `sort_order`。

## 前端接入

票务“乐园导览”页直接调用 `GET /api/bff/content/mini-program/park-guide`。主地图按 `imageSrc` 渲染；当 `sections` 为空时隐藏“服务分区”，不要把主地图补成分区卡片。

## 发布

待发布后端模块：`menu`、`bff`。本记录只完成接口补齐和本地验证，未执行环境发布。

## 验证

- `mvn -q -pl hellokitty-park-menu-service,hellokitty-park-bff-service -am -Dtest=ParkGuideRuntimeViewsTest,BffParkGuideControllerTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
