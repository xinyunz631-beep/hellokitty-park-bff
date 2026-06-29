# 小程序首页运营配置前端读取要求

日期：2026-06-29

## 背景

生产小程序首页资源位已切换为运营配置驱动。首页热玩榜单、节目单、精选活动和精彩推荐需要读取 `/api/bff/content/mini-program/ads?pagecode=index` 返回的生产配置，不再使用前端 mock 数据。

## 涉及接口

| 方法 | Path | 说明 |
| --- | --- | --- |
| GET | `/api/bff/content/mini-program/ads?pagecode=index` | 首页资源位聚合，`data[slotCode] = ads[]` |
| GET | `/api/bff/content/mini-program/slots/{slotCode}/ads` | 单资源位列表页，返回 `{slotCode: ads[]}` |
| GET | `/api/bff/content/mini-program/ads/{id}` | 广告详情，返回统一小程序广告详情 DTO |

## 当前生产配置口径

| 资源位 | 用途 | 当前要求 |
| --- | --- | --- |
| `index_nav_grid` | 首页 icon/底部导航图标 | 保持配置原样，前端不得被其他资源位覆盖图标或跳转 |
| `index_schedule` | 首页节目单卡片、节目单详情 | 首页显示配置的图片、标题和描述；详情只渲染 `richText/richTextHtml` |
| `index_hot_project` | 首页热玩榜单、热玩列表、热玩详情 | 按 `sortOrder` 排序；`jumpParams.legacyType` 区分 `ride/show`；`jumpParams.likeCount` 展示点赞/人气 |
| `index_activity` | 精选活动 | 使用生产配置首页图和详情富文本；当前仅 1 条时，“查看全部”和卡片点击都进入同一详情 |
| `index_recommend` | 精彩推荐 | 使用生产配置图片、标题和简介；简介可从 `subTitle/subtitle` 或 `description` 读取 |
| `index_play_life` | 玩转乐园 | 按旧首页 `playParkList` 展示“吃/住/行/游/购/娱/商/学/情”9 条 |

## 前端改造要求

1. 首页所有资源位从 `data[slotCode]` 读取数组，不再依赖 `data.page` 或 `data.slots[]`。
2. 热玩列表恢复 `游乐设施/演出` Tab。过滤依据为 `ad.jumpParams.legacyType`：`ride` 表示游乐设施，`show` 表示演出；没有该字段的数据放入全部列表但不强行归类。
3. 热玩卡片和详情的点赞/人气优先读取 `ad.jumpParams.likeCount`，没有值时展示 `0` 或按现有空态处理。
4. 首页卡片、列表卡片和详情页的展示文案建议按 `subTitle/subtitle -> badgeText -> content -> description` 兜底读取；全部为空或 `null` 时不要渲染副标题、状态标签、空白占位或重复标题。
5. `index_activity` 当前生产只返回 1 条“丛林大冒险”。首页卡片点击和“查看全部”点击必须进入同一个广告详情；资源位只有 1 条可见广告时，“查看全部”不要先进入列表页再二次点击。
6. 详情页只渲染 `GET /api/bff/content/mini-program/ads/{id}` 返回的 `richText/richTextHtml`。字段为空时不要追加前端 mock 图片、旧富文本或额外说明图。
7. 节目单详情的 `richText/richTextHtml` 图片需要自适应小程序宽度，避免出现横向放大和裁切。
8. `jumpType=custom` 且 `jumpTarget=ad:detail` 时打开现有广告详情页，并用当前广告 `id` 拉取详情。

## 本次生产数据调整

- `index_activity` 已切为“丛林大冒险”：首页图使用旧后台 R 小游戏横幅，详情富文本使用旧接口 `articleId=10003` 的 5 张 GIF。
- `index_recommend` 已切为旧首页 `recommendList` 前两条：“冬日游园惊喜”“乐园助力，嗨吃玩乐”，并补齐旧 `articleBrief` 简介。
- `index_play_life` 已切为旧首页 `playParkList` 9 条“吃/住/行/游/购/娱/商/学/情”配置。
- `index_hot_project` 已保留旧后台排序和分类，并按旧首页接口同步前三条点击/点赞数；详情页额外富文本图已移除。

## 验证

- 生产库已备份 `index_activity`、`index_recommend`、`index_play_life`、`index_hot_project` 调整前数据。
- 旧后台图片资源已通过公网 `200 OK` 验证。
- 本记录仅补充前端读取契约，不新增或修改接口路径。
