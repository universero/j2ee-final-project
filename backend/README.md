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

dev 的 60 条汇报活动仅在本地库缺失时初始化。之后每次启动只按当前日期刷新报名和举办时间，并同步标题与类别匹配的活动封面；活动名称、简介、详情及手工修改不会被启动流程重写。

开发和生产前端均使用同源 `/api`。开发时 Vite 将请求转发至 8081，生产部署时由反向代理把 `/api` 转发至后端。

后端的演示登录接口仅在 `dev` profile 下启用，登录页的演示账号选择仅出现在 Vite 开发环境。

## 学生注册与登录

- `ACTIFUL_SCHOOL_EMAIL_DOMAINS` 接受逗号分隔的学校邮箱域名。匹配忽略大小写，并校验完整域名。留空时注册关闭。
- `SPRING_MAIL_USERNAME` 填写 QQ 发件邮箱，`SPRING_MAIL_PASSWORD` 填写其新 SMTP 授权码。后端使用 `smtp.qq.com:465` 和 SSL/TLS。密码登录独立于邮件服务。
- 注册时校验学号、姓名、学校邮箱、自设密码和注册验证码。登录时填写学号，可用密码或发送至绑定邮箱的登录验证码。两种验证码各自有效 5 分钟，最多校验 5 次，成功后即失效。每个邮箱同用途的发送间隔至少 1 分钟，注册和登录共享邮箱每小时上限。
- 登录学号按字符串保存并统一大写，前导零保留。注册后，资料编辑可以更新姓名、昵称和院系，绑定邮箱、登录学号和学生身份由注册记录固定。

## MySQL

配置 `DB_URL`、`DB_USER`、`DB_PASSWORD`，使用默认 Spring profile。已有数据库先备份，在已选中的 Actiful 库执行 `backend/database/student-auth-migration.sql`。尚未应用资料迁移的旧库需先执行一次 `backend/database/profile-migration.sql`。学生认证迁移可重复执行，保留用户和报名记录。新库使用 `database/init.sql`，脚本含 `DROP TABLE`，仅供初始化。应用不会自动执行 MySQL DDL。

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
- POST /api/auth/email-code 接收 `studentNo`、`email`，为注册发码。
- POST /api/auth/register 接收 `studentNo`、`name`、`email`、`password`、`code`，创建学生账号并建立会话。
- POST /api/auth/login 接收 `studentNo`、`password`，建立会话。
- POST /api/auth/login/email-code 只接收 `studentNo`，统一返回发码请求结果。
- POST /api/auth/login/email 接收 `studentNo`、`code`，建立会话。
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
