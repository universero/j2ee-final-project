# 我的活动、草稿与创建页交接

## 已实现前端

- `/me/activities`：我报名的、我创建的两栏，小封面 + 名称。右栏分已发布和草稿箱；草稿点击继续编辑，发布活动点击进入详情。
- `/create`：大标题直接编辑、时间、分类、举办方、校区、地点、人数、介绍，右侧封面预览；顶部保存草稿/发布。
- `/activities/:id/edit`：编辑自己的草稿。暂不允许修改已发布活动，避免变更已确认的报名规则。
- 所有详情展示信息均可填写（统计、创建者、发布时间、用户状态由服务端产生，不让用户填写）。department 为旧接口兼容字段，不作为新表单的必填项，主办单位用 organizerName。
- 封面支持预置图片或 URL。演示模式还支持本地 JPG/PNG/WebP 图片（1MB 以内）；真实图片上传尚无服务，真实模式不显示本地上传，避免把 base64 当作服务器图片地址。
- 时间统一按北京时间录入，提交带时区 ISO 8601；展示转换为 Asia/Shanghai。
- 离开未保存表单/刷新会提示；提交期间防重复操作；读取/保存失败保留错误提示，401 时保留表单并提示新标签页登录。

## 演示与真实模式

后端仍为空框架，当前默认演示模式：`VITE_ACTIVITY_DEMO` 未设置或不等于 `false` 时使用浏览器 localStorage，所有页面有演示标注。草稿、发布和本地活动的报名在当前浏览器持久化，刷新不丢失；不同浏览器不共享，也不代表真实登录用户。本地示例活动可自行报名，然后在我报名的列表看到；取消后移出列表。

后端就绪后设置 `VITE_ACTIVITY_DEMO=false` 并重启 Vite；前端切换真实请求，不会上传/混合本地演示数据。真实模式接口必须鉴权。本地数据键 `actiful.activities.demo.v1`，只用于原型，不存用户隐私。

`/activities/demo` 是校园音乐会样例，报名后也会进入“我报名的”；该样例不计入“我创建的”。本次新建活动使用 `/activities/local-…`，报名同样与我的活动联动。真实数字 ID 仍请求既有详情接口。

## 新接口（OpenAPI 可导入 Apifox）

| 方法 | 路径 | 用途 |
|---|---|---|
| GET | /api/me/activities | `{joined: ActivityListItem[], created: ActivityListItem[]}` |
| GET | /api/me/activities/{id} | 当前用户活动的编辑表单 |
| POST | /api/me/activities | 创建草稿或直接发布 |
| PUT | /api/me/activities/{id} | 保存已有草稿/发布已有草稿 |

POST/PUT 请求均为完整 ActivityForm 加 `publishStatus: draft/published`。成功 200 返回 OwnedActivity（包括字符串 id、表单、publishStatus、updatedAt）。真实 ID 用十进制字符串，详情报名 API 仍使用数值 ID。列表返回按最近报名/最近更新倒序；joined 仅本人有效 CONFIRMED；created 包含本人的草稿和已发布活动。初版不分页，后续大量活动时统一升级分页契约。公开下架活动的记录展示需后续增加对应列表状态，本期管理模块未实现。

请求字段：title、coverUrl、categoryId、campus、location、organizerName、description、registrationStart、registrationEnd、startTime、endTime、capacity、publishStatus。用户/创建者从会话获取，不能信任客户端传入的所有者。新接口保持之前的 Session 与 CSRF 约定。

## 保存与发布规则

- 草稿允许字段缺失（前端用空字符串/null 表示），即使没有名称也能保存，列表显示“未命名活动”。空日期持久化为 NULL，读取时转回空字符串。文本长度和非空数值类型仍须校验。
- 发布全部字段必填。名称/举办方最多 200 字、校区 100 字、地点 500 字、介绍 10000 字、图片 URL 2048 字。容量为 1–100000 的整数；categoryId 必须为固定分类叶子。
- 报名开始 < 报名截止 <= 活动开始 < 活动结束；发布时，报名截止还必须晚于服务端当前时间。
- URL 只接受 http/https 或系统预置 `/images/…`；不接受脚本 URL、本地文件路径或客户端 data URL。图片缺失前端有提示和回退，后端不应任意请求用户提供的内网链接。
- PUT 只能操作当前用户的 draft。发布须在事务内校验并原子更新，状态失败不能出现半发布结果；防并发覆盖和重复发布。POST 建议后续接入 Idempotency-Key，网络不确定时应先查列表确认，避免盲目重发创建。
- `/me/activities/{id}` 对非本人返回 404。公共详情绝不能读取草稿；发布后才能出现在公共列表。

## 数据库调整

已更新 `backend/database/activity-detail.sql` 新库方案：category_id、capacity、四个时间允许草稿为 NULL；published 有完整性 CHECK。空文本须 trim 后校验。真实数据库尚未执行，已建表者需自行写 ALTER 迁移，不能重复运行 CREATE。

SQL 时间顺序 CHECK 对已填写时间仍生效，草稿需允许暂时不正确的先后顺序时后端迁移请按下面规则：仅在 published 时强制时间关系；发布 API 必须重复校验。当前提供的新库脚本也以发布状态作为时间约束条件。

## 验证

前端类型检查与生产构建通过；浏览器验证空表单不能发布、只填标题封面可存草稿、刷新仍保留、重新打开恢复、补齐字段发布、进入详情、报名后同时出现在两栏。已验证取消后移出报名列表；时间冲突、后端鉴权/持久化需按对应场景联调。新增接口尚未实现服务端。

## 活动简介补充

新增 summary（选填，最多 300 字），草稿、保存和读取均携带；发布不要求填写。独立于必填 description 活动详细介绍。旧草稿读取时默认空字符串。新库 SQL 已加入 summary；已建库执行：ALTER TABLE activities ADD COLUMN summary VARCHAR(300) NOT NULL DEFAULT '';

## 编辑页视觉与字段更新

此节覆盖前文对简介长度、description 必填的约定。只保留一个可选 summary 活动简介（最多 10000 字），description 不再单独编辑或作为发布必填项；提交时为兼容旧接口，将 description 同步为 summary。旧草稿用 summary || description 恢复内容。数据库已有实例需要将 summary 扩为 VARCHAR(10000)，新增 title_font VARCHAR(20) NOT NULL DEFAULT 'sans'，并移除发布时 description 非空的 CHECK；本仓库仅更新新库建表方案，尚未执行迁移。

新增 titleFont，白名单 sans / serif / kai，默认 sans；保存、表单读取、列表、详情均应返回。分别为中文黑体、宋体、楷体系统字体栈，缺字体设备有回退。数据库存 title_font，不能直接使用客户端任意 CSS。Apifox 两份 OpenAPI 均已更新。

创建编辑页改为白色背景；活动名称下可选择字体；“活动地点”“人数上限”使用明确标题。活动时间和报名时段点击后展开月历，选择起止日期及时刻，确认提交，取消不改变字段。日期均按北京时间解释，发布时仍校验两个时段的完整性与顺序。
