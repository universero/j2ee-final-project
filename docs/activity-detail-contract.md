# 活动详情与直接报名交接说明

本次交付为前端类型、请求方法、MySQL 新库建表方案和 OpenAPI 契约。backend 原为空目录，没有实现或部署服务；SQL 尚未执行。详情页组件、登录接入、管理员页不在本次改动内。

## 已确认范围

只支持直接报名与取消。均需登录，均在 registrationStart <= 服务端当前时间 < registrationEnd 内操作；截止瞬间起不能报名或取消。满额不允许新报名，但已报名者在窗口内仍可取消。取消释放名额，可在窗口内重新报名。容量为正整数，本期没有不限人数模式。

不做参与资格限制、抽签或报名表单；不新增 participantRequirements。报名时服务端从登录用户资料读取姓名、邮箱并保存快照，客户端不提交用户 ID 或个人信息。若登录用户资料缺失，返回 409 PROFILE_INCOMPLETE，不静默创建不完整记录。

举办方仅存自由文本 organizer_name，详情响应 organizer.name。与 department（院系字段）相互独立，不用于判断权限；created_by 单独记录创建者。公开详情不返回报名者姓名、邮箱、名单。创建者名单接口留待后续模块。

## 文件与接入

- frontend/src/services/activity.ts：扩充 Activity 类型；fetchActivity、registerActivity、cancelActivityRegistration，均返回 Activity。
- frontend/src/services/request.ts：统一 /api 请求、携带 Cookie、ApiError。可设置 VITE_API_BASE_URL；跨域时后端需配置具体来源和凭据，或用同源代理。
- frontend/src/constants/activityCategories.ts：固定分类 ID，与 SQL 同步。
- backend/database/activity-detail.sql：MySQL 8.0.16+ 新库建表及分类种子；不是 ALTER 迁移，不要直接在已有同名表的数据库执行。用户表未建，用户外键待后端对接补齐。
- docs/activity-detail.openapi.json：Apifox 导入 OpenAPI 文件即可创建三个接口。接口尚未实现，不代表已经可请求。

目前登录页仍是静态表单。契约暂定 Session Cookie（JSESSIONID）；登录成功后认证模块需下发与会话绑定的 CSRF token，放入 meta[name="csrf-token"]，请求层写操作会通过 X-CSRF-Token 提交，后端必须校验。若团队最终使用 Bearer Token，需统一修改请求层和 OpenAPI 安全定义。

## 接口

| 方法 | 路径 | 请求体 | 成功 |
|---|---|---|---|
| GET | /api/activities/{id} | 无 | 200 最新详情 |
| POST | /api/activities/{id}/registrations | 无 | 200 最新详情 |
| DELETE | /api/activities/{id}/registrations/me | 无 | 200 最新详情 |

GET 对游客开放，仅公开 published 活动。其他发布状态公开访问返回 404，不泄露草稿；若页面加载后活动下架，写操作返回 409 NOT_PUBLISHED（取消活动为 ACTIVITY_CANCELLED）。

所有时间返回带时区的 ISO 8601，例如 2026-12-01T09:00:00+08:00；数据库 DATETIME 按 Asia/Shanghai 写入和读取。约束：报名开始 < 报名截止 <= 活动开始 < 活动结束。

详情包含完整展示字段、categoryId/category、organizer.name、capacity、participantCount、myRegistration、joined、serverTime、canRegister/cannotRegisterReason、canCancel/cannotCancelReason。精确类型以 OpenAPI 为准。游客 myRegistration=null。joined 仅在本人 CONFIRMED 时为 true，人数仅统计 CONFIRMED。

## 按钮与业务错误

报名不可用原因优先级：LOGIN_REQUIRED → ACTIVITY_CANCELLED/NOT_PUBLISHED → ALREADY_REGISTERED → REGISTRATION_NOT_STARTED → REGISTRATION_CLOSED → ACTIVITY_STARTED → CAPACITY_FULL。允许操作时原因必须为 null。已报名用户优先展示“已报名”，再根据 canCancel 展示取消入口。游客可显示“登录后报名”，登录后回到原详情路径，不自动提交报名。

取消不可用原因优先级：LOGIN_REQUIRED → ACTIVITY_CANCELLED/NOT_PUBLISHED → NOT_REGISTERED → REGISTRATION_NOT_STARTED → REGISTRATION_CLOSED → ACTIVITY_STARTED。满额不影响取消。

| HTTP | code | 说明 |
|---|---|---|
| 400 | INVALID_ARGUMENT | 非法活动 ID 或参数 |
| 401 | LOGIN_REQUIRED | 未登录或登录过期 |
| 403 | CSRF_INVALID / FORBIDDEN | 写请求校验失败或权限不足 |
| 404 | ACTIVITY_NOT_FOUND | 不存在或公开不可见 |
| 409 | NOT_PUBLISHED / ACTIVITY_CANCELLED | 活动不能继续操作 |
| 409 | REGISTRATION_NOT_STARTED / REGISTRATION_CLOSED / ACTIVITY_STARTED | 不在允许时间内 |
| 409 | CAPACITY_FULL | 已满员 |
| 409 | PROFILE_INCOMPLETE | 登录用户缺少姓名或邮箱 |

统一错误体：{"code":"CAPACITY_FULL","message":"活动名额已满"}。网络错误保留页面并提示重试；401 引导登录；409 展示原因并重新获取详情；404 展示不可访问状态。按钮提交期间禁用，防止重复点击。

重复报名：在活动可操作、窗口有效时，若已经 CONFIRMED，返回 200 当前详情，不重复创建、不因满额拒绝。重复取消：在上述条件内，对已取消或无记录者返回 200，不插入取消记录。窗口外即使重复请求也返回 REGISTRATION_CLOSED；幂等不绕过规则。canRegister=false/ALREADY_REGISTERED、canCancel=false/NOT_REGISTERED 是按钮提示，不妨碍上述重试语义。

## 后端事务要求

1. 开启事务，按活动 ID SELECT ... FOR UPDATE；报名、取消及修改活动时间/容量/发布状态都必须使用同一活动锁。
2. 获取锁后读取服务端当前时间，校验发布状态、报名窗口和活动时间；不能使用客户端时间或加锁前的旧时间。
3. 从会话读取用户，查询唯一报名关系。报名先处理已报名重试，再校验资料、统计 CONFIRMED 与 capacity 比较；取消不校验容量。
4. 报名插入或复用 CANCELLED 记录，复制当前姓名/邮箱、更新时间、清空 cancelled_at；取消仅将本人记录改成 CANCELLED，保留快照和记录。
5. 在同一事务中查询最新人数和本人状态，生成响应，提交成功后返回。唯一约束 (user_id, activity_id) 防重复。

系统管理员入口仍须由当前用户角色控制，管理接口由后端鉴权；本次没有新增管理页面或管理 API。

## 分类

沿用 Design.md：交流体验（讲座、嘉宾见面会、主创交流、文艺体验）；竞赛（学科竞赛、体育竞赛、文艺竞赛）；实践服务（志愿服务、社会实践）；校内兼职（勤工助学、临时活动协助）。每个活动一个叶子 category_id，父级是性质；不是自由标签，也不与举办方混用。创建/编辑接口必须验证叶子 ID。

SQL 已提供分类种子，但仓库没有现有活动数据或可连接数据库，尚未实际写入数据库、也没有为真实活动批量打标签。后端执行 SQL 后，新活动必须选择类型；已有数据需要逐条映射到对应叶子类型，不能随意填默认分类。

本契约覆盖旧 Design.md/校园活动平台初步设计.md 中与本模块冲突的抽签、报名表单及举办方预置规则，其余模块另行讨论。

## 联调验收

游客浏览和登录返回；未开始、窗口内、截止瞬间、已开始；正常报名、重复报名、满额、最后一名的并发竞争；正常取消、重复取消、取消释放名额、取消后重报；截止后拒绝取消；下架/取消后的旧页面提交；服务端会话失效；公开响应无他人信息。至少两个用户同时争抢最后一个名额，最终只能有一个有效新增报名。

## 详情页前端（已实现）

新增 ActivityDetailPage.vue 与 /activities/:id 路由。/home 中提供演示卡片，/activities/demo 使用明确标注的内存模拟数据，可体验报名、取消与人数变更；刷新重置，不发送报名请求。真实数字 ID 使用上述 API，失败不会自动替换成演示数据。桌面为左信息右海报，窄屏海报置顶。

页面处理加载、错误重试、图片失败、报名处理中、登录跳转（/login?redirect=原路径）、截止时间变化与后端冲突。登录页尚需实现 redirect 的站内跳转。后端决定最终报名权限，前端每秒按 serverTime 校准检查时间边界，服务端返回仍为最终依据。此次未新增或修改 API。

验证：npm run build（包含 vue-tsc）通过，修改的页面/路由/侧栏通过 ESLint；浏览器验证演示报名 86→87、取消 87→86 及真实 ID 的错误状态。真实登录、并发与数据库事务仍待后端联调。
