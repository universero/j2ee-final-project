# Actiful Java 后端

Java 21 + Spring Boot 3.5.8 + Spring JDBC。已实现个人资料、头像、会话、活动发现、活动管理和报名 API。

## 本地联调

推荐统一启动：

```sh
cd frontend # 从项目根目录进入
npm install # 首次安装前端依赖
npm run dev
```

该命令先启动后端、等待 `/api/health`（数据库也正常）通过，再启动前端。后端异常退出时会一并关闭本次启动的前端，防止留下“页面能打开但所有接口 502”的状态。Ctrl+C 停止本次启动的服务。若复用了已经健康的后端，不会把该外部进程关掉。

Java 21 必须安装。没有系统 Maven 时，backend/mvnw 会从 Maven 官方仓库下载并校验 SHA-512，将 Maven 与依赖缓存到 backend/.tools（Git 忽略），不再依赖 /tmp。首次下载需要联网，首次启动最多等待 10 分钟，之后直接复用缓存。复制源码到新电脑时仍需首次联网下载。

单独启动后端（在 backend/）：

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

只做静态页面且不使用账号接口时，前端可执行 `npm run dev:frontend`；该命令不保证后端在线。统一启动遇到端口被其他程序占用会报错停止，不会自动杀其他程序。

监听 127.0.0.1:8081。dev 使用 H2 文件数据库 data/actiful，重启保留修改；头像在 data/avatars。dev 提供两个固定开发账号（学生 id=1、老师 id=2）和覆盖活动筛选的示例数据，前端登录页可以选择账号。注销后开发账号不会自动复活。

frontend/.env.development 已启用 VITE_ACCOUNT_BACKEND=true，Vite 将 /api 转发至 8081。重启前端 npm run dev 后进入 /login 登录。正式构建需自行配置 VITE_ACCOUNT_BACKEND=true 和 VITE_API_BASE_URL=/api，反向代理 API。

开发登录不验证密码，只用于本机联调。默认配置不启用 dev，/auth/dev-login 不存在；正式环境需将学校登录或邮箱验证码登录接到服务端会话（认证成功后更新 Session ID 并设置 Long 类型 userId），不能开放开发登录。

## MySQL

配置 DB_URL、DB_USER、DB_PASSWORD 环境变量，启动时不要启用 dev。已有数据库执行一次 backend/database/profile-migration.sql（先备份）；新库 database/init.sql 已有新增字段，不能再执行迁移。init.sql 含 DROP TABLE，不要对已有数据库重新运行。已建好的开发库如需补充筛选示例，只执行 database/expand-activity-seeds.sql。应用不会自动执行 MySQL DDL。

新增 nickname、student_no、deleted_at；学号以字符串保留前导零。学生必填学号，老师工号可空。身份类型可编辑不代表授予管理员权限，roles/email/account_status 不接受资料编辑请求。昵称/姓名最多 50，院系最多 100；学号/工号最多 50，仅字母数字和连字符。

## API

统一响应 {code:'OK',data:...}。使用 HttpOnly Session Cookie；所有写请求需要 X-CSRF-Token。先 GET /api/auth/csrf 获取 token。后端检查账号状态，注销后其他 Session 也会在下一次请求被拒绝。

- GET /api/me：当前资料，未登录 401。
- PATCH /api/me：完整 nickname,name,studentNo,userType,department；不允许额外属性，角色不能自改。
- GET /api/health：应用与数据库健康检查。
- GET /api/activities：公开活动分页、关键词/校区/分类/日期筛选及排序；只返回 published。
- GET /api/activities/hot：按有效报名人数返回热门活动。
- GET /api/activities/{id}：公开活动详情；登录后同时返回本人报名状态和可操作原因。
- POST /api/activities/{id}/registrations：本人直接报名；活动行加锁后校验时间窗口和容量，重复请求幂等。
- DELETE /api/activities/{id}/registrations/me：取消本人报名并释放名额，重复请求幂等。
- GET /api/me/activities：当前账号创建的活动和有效报名。
- GET /api/me/activities/{id}：读取本人活动编辑表单；非本人统一返回 404。
- POST /api/me/activities：创建草稿或直接发布；身份只取 Session，不接受客户端所有者字段。
- PUT /api/me/activities/{id}：保存或发布本人草稿；已发布活动不可再次编辑。
- POST /api/me/avatar：multipart 文件 file，最多 2 MB；Java ImageIO 解码并裁切到 512px PNG；JPG/PNG 可用，WebP 取决于 ImageIO 插件，缺少插件会明确拒绝。
- GET /api/me/avatar：会话所属头像，不可按其他用户 ID 任意读取。
- DELETE /api/me/avatar：恢复默认头像。
- POST /api/auth/logout：使当前会话失效并清理 Cookie。切换账号调用此接口后跳转登录页。
- DELETE /api/me：body {confirmation:'注销账号'}。事务中禁用、记录注销时间、匿名化用户资料并移除角色，保留用户主键及活动/报名历史，删除头像文件，所有旧会话不再有效。历史报名姓名/邮箱快照保留供活动记录使用。
- POST /api/auth/dev-login：仅 dev，可用 userId 1 或 2，服务端更换会话并检查账号状态。

活动状态不单独存“时间状态”；是否未开始、报名中、已截止或已结束均由服务端当前时间与四个时间字段计算。发布状态只保存 draft/published（数据库仍兼容后续 offline/cancelled）。

## 测试

```sh
mvn test
```

测试使用内存 H2，与本地文件和 MySQL 隔离。当前覆盖 10 个端到端场景：跨账号读取、资料保存、CSRF、字段验证、拒绝角色注入、退出/注销、公开活动查询、草稿与发布校验、所有权隔离，以及报名/取消的幂等和人数变化。

默认使用 8081 避免与外部 Tomcat 的 8080 冲突。改后端 PORT 时也需同步 frontend/vite.config.ts 代理目标。

## 长期运行

npm run dev 用于本地开发，需要保持终端运行；电脑关机或服务停止后仍需重启。对外长期访问应构建前端静态资源、打包 Java JAR，并在服务器用进程管理器自动启动和异常重启，反向代理 /api 到后端，监控 /api/health。不能把本机开发预览当成长期部署。正式环境不启用 dev 登录；MySQL 连接和迁移单独配置。
