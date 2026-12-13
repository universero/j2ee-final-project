# Actiful 完整演示环境

在项目根目录运行，要求 JDK 21、Node.js 和已安装的前端依赖。先停止占用 8081、5173 的开发服务。

```sh
cd frontend
npm run showcase
```

打开 http://127.0.0.1:5173/ ，通过登录页切换账号。Ctrl+C 停止。普通 npm run dev 保持原有模式。完整演示启用 dev,showcase 两个 Spring profile，通过 Vite 代理连接本地 H2（backend/data/showcase.mv.db）。仅用于本机演示，请勿对外开放开发登录。不要覆盖 Spring 数据源配置指向业务库。AA 自然语言解析仍需要后端已有的 DEEPSEEK_API_KEY。

- 张同学首次有 4 场未来活动、5 场历史活动、2 条已取消记录。个人中心只显示确认报名。可试着报名、取消、重新报名。
- 李老师有已发布活动和草稿。可修改草稿并发布，封面可留空。陈同学、院级和社团管理员可用于对比不同账号的活动列表。系统管理员不提供快捷登录。
- 首次创建 500 个普通学生账号、30 个举办方账号及 1 个系统管理员。公开活动按普陀 75、闵行 60、临港 15 分配，另有 12 个草稿、5 场下架、3 场取消。满员由实际 CONFIRMED 报名数决定。
- 每天首次启动及北京时间 00:05 检查一次。同日已完成的批次跳过。按各校区报名中数量、分类、明晚场次、周末短场和关键词缺口追加活动。不会重排已报名活动，不会删除历史，不会给登录账号重置报名。后续总数和比例会随使用变化。活动时间以北京时间显示，停机期间不会运行定时任务。
- 初始选题在 backend/src/main/resources/demo-topics.txt。Seed.java 和 DemoData.java 位于 backend/src/main/java/cn/actiful。showcase.sql 补齐 H2 演示表字段。请勿对完整库运行活动版的 apply 或 clean，已有报名保护会阻止操作。

## 单独执行完整脚本

如果需要在已初始化的独立演示库离线执行，配置下面的 DEMO_URL 等变量，再从项目根目录执行 ./database/demo/seed.sh full。H2 需要先用上述演示模式建表并停服。MySQL 仅支持完整表结构，见下文的空封面说明，额外保留 init.sql 原来的账号和样例。自动维护与演示页面接口只在 H2 的 dev,showcase 模式启用。

## 仅生成活动的原始模式


从项目根目录执行，要求 JDK 21。预览和排期测试无需数据库。写库需要后端 Maven 依赖中的 JDBC 驱动，seed.sh 自动查找 backend/.tools/repository 和 ~/.m2/repository。

```sh
./database/demo/seed.sh preview
./database/demo/seed.sh test
```

预览先列校区统计和关键词覆盖，再依次打印校区、策划状态、分类、标题、报名开始、报名截止、活动开始、活动结束、容量、简介。时间为北京时间。test 检查连续七天每小时第 59 分钟的排期。检查使用 AA 可检索的标题、简介和分类做字面匹配，不调用模型。

## 选择一个演示库

**H2 开发库**　先用 dev 配置启动一次后端建表，再停掉后端释放文件锁。从项目根目录执行以下命令。H2 精简表缺少的举办方、详情等字段会跳过，空分类表自动补齐 11 个叶子分类。

```sh
export DEMO_URL="jdbc:h2:file:$PWD/backend/data/actiful;IFEXISTS=TRUE;MODE=MySQL;DATABASE_TO_LOWER=TRUE"
export DEMO_USER=sa DEMO_PASSWORD=''
./database/demo/seed.sh apply 2
```

**MySQL 8**　适用于 database/init.sql 对应的独立演示库。不要为导入活动重跑 init.sql，它会删除原表。原发布约束要求封面非空，若仍存在，需在选定的演示库单独执行一次 allow-empty-cover.sql。此文件会放宽该库所有已发布活动的封面要求，保留其他完整性检查。请勿用于共享正式库或旧版 backend/database/activity-detail.sql 表结构。脚本本身不会放宽约束。

```sh
export DEMO_URL='jdbc:mysql://localhost:3306/campus_activity?connectionTimeZone=Asia/Shanghai'
export DEMO_USER='你的数据库用户名'
# 在环境变量 DEMO_PASSWORD 中提供密码
./database/demo/seed.sh apply 2
```

2 是已有创建者用户 ID 示例，按目标库替换。所有活动共用该账号，显示举办方来自 demo-topics.txt。本阶段不创建账号或报名记录。活动名称、地点、奖励和岗位均为演示设定。

## 刷新与清理

- 重新执行 apply 会按执行时刻刷新脚本活动的时间字段，保留 ID、后补封面和其他内容。预览展示模板排期，不检查数据库中的人工修改。
- 首次写入创建 demo_activity_keys 映射表，以选题标题关联数据库生成的主键。遇到同校区同名的外部活动会回滚。不要随意修改已导入的选题标题。
- 仅在需要删除整批演示活动时执行 ./database/demo/seed.sh clean，会连同后补封面字段一起删除。分类和映射表结构保留。发现脚本活动已改名或存在任何报名记录时，刷新和清理均停止，避免影响报名历史。
- 150 场按普陀、闵行、临港分为 75、60、15 场。预留满员的 6 场当前仍可报名，后续按预览中的标题补齐 CONFIRMED 记录才会满员。当天时间不足时自动顺延。状态由系统按时间和人数判断，不写入虚构状态。
