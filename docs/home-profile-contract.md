# Home 个人中心更新

资料编辑、账号退出/切换/注销与头像上传现已新增 Java 后端实现，参见 [后端说明](../backend/README.md)。此前“尚未实现”描述已由本次实现取代。

可编辑 nickname、name、studentNo、userType、department；角色仍由系统管理。MySQL 新增字段见 backend/database/profile-migration.sql。用户主动选择 STUDENT / TEACHER 只改变资料展示，不授予管理权限。

开发环境 frontend/.env.development 启用服务端个人中心。H2 持久化与前端演示 localStorage 相互独立，不自动导入旧演示资料或活动。生产认证尚待学校/邮箱登录集成，开发登录接口只在 dev 可用。

管理员范围、正式认证、历史记录匿名化范围仍需团队确定。当前注销保留历史报名姓名/邮箱快照；账号用户行匿名化、禁用并记录 deleted_at，不物理删除活动外键关联记录。

创建者报名限制仍保留此前前端演示实现；正式活动报名后端尚未实现，需在其事务中按当前会话与 activities.created_by 校验。个人中心后端不能替代活动报名后端。
