# 活动日程提醒通知契约

## 产品形态

- 侧边栏底部新增「通知」铃铛入口，登录用户可见，未登录隐藏。
- 铃铛显示未读数角标（超过 99 显示 `99+`）；点击弹出通知面板（悬浮窗，不是独立页面）。
- 面板列出最近 30 条通知：标题（活动名快照）、内容、类型标签、相对时间；未读条目高亮并带圆点。
- 点击通知跳转到对应活动详情页，同时把该条标记为已读；面板头部提供「全部已读」。
- 前端每 60 秒轮询一次，路由切换后若之前是未登录状态会立即重试，保证登录后角标尽快出现。

## 通知类型

| type | 触发时机 | 内容示例 |
|---|---|---|
| REGISTRATION | 报名成功时立即推送 | 报名成功！《xx》将于 MM-dd HH:mm 开始，留意日程安排。 |
| REMINDER_DAY | 已报名活动的开始时间进入 24 小时窗口（且大于 1 小时） | 你报名的《xx》将于 MM-dd HH:mm 开始，记得安排时间参加。 |
| REMINDER_HOUR | 开始时间进入最后 1 小时窗口 | 你报名的《xx》将于 MM-dd HH:mm 开始，快到时间了，准时前往参加吧！ |

提醒只针对 `publish_status='published'` 且报名状态为 `CONFIRMED` 的活动；开始时间已过的活动不再提醒。
定时任务每分钟扫描一次（`actiful.notification-sweep-interval-ms` 可调），窗口错开且服务重启后会补发，
`(user_id, activity_id, dedup_key)` 唯一索引保证同一事件只推送一次。重复报名、取消后再次报名共用活动
维度去重键，不会重复打扰。

## 数据库

`notifications` 表（H2 见 `backend/src/main/resources/dev-schema.sql`，MySQL 见 `database/init.sql`）：

| 字段 | 说明 |
|---|---|
| id | 主键 |
| user_id | 接收用户 |
| activity_id | 关联活动 |
| type | REGISTRATION / REMINDER_DAY / REMINDER_HOUR |
| dedup_key | 去重键，REGISTRATION 附带报名分钟时间戳 |
| title | 活动标题快照 |
| content | 展示文案 |
| read_at | 已读时间，NULL 表示未读 |

## 接口（Session + CSRF 约定与既有接口一致）

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | /api/me/notifications | `{items: NotificationItem[], unread: number}`，未登录 401 `LOGIN_REQUIRED` |
| POST | /api/me/notifications/{id}/read | 标记单条已读，返回 `{unread}` |
| POST | /api/me/notifications/read-all | 全部已读，返回 `{unread}` |

NotificationItem：`{id, activityId, type, title, content, read, createdAt}`；`id`、`activityId` 为数值，
`createdAt` 为带时区 ISO 8601，前端转换为相对时间展示。列表按创建时间倒序，固定返回最近 30 条。

## 边界与后续

- 未登录请求通知列表返回 401，前端以此判断是否渲染铃铛，不弹错误提示。
- 标记已读接口对不属于当前用户的通知不生效（SQL 带 user_id 条件），重复标记幂等。
- 已发布活动目前不允许编辑（草稿才能改），因此暂无「活动时间变更」通知类型；未来若开放已发布活动的
  时间调整，在变更处对 CONFIRMED 报名者补发 SCHEDULE_CHANGE 通知即可（dedup_key 用新时间戳）。
