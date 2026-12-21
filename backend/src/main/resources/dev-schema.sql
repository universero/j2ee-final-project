CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 email VARCHAR(191) NOT NULL UNIQUE,
 name VARCHAR(50) NOT NULL DEFAULT '',
 nickname VARCHAR(50) NOT NULL DEFAULT '',
 student_no VARCHAR(50),
 avatar_url VARCHAR(500),
 user_type VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
 department VARCHAR(100),
 account_status TINYINT NOT NULL DEFAULT 1,
 deleted_at TIMESTAMP NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS student_credentials (
 user_id BIGINT PRIMARY KEY REFERENCES users(id),
 student_no VARCHAR(50) NOT NULL UNIQUE,
 password_hash VARCHAR(255) NOT NULL
);
CREATE TABLE IF NOT EXISTS email_login_codes (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 email VARCHAR(191) NOT NULL,
 code_hash CHAR(64) NOT NULL,
 expires_at TIMESTAMP NOT NULL,
 used_at TIMESTAMP NULL,
 created_at TIMESTAMP NOT NULL
);
ALTER TABLE email_login_codes ADD COLUMN IF NOT EXISTS purpose VARCHAR(8) NOT NULL DEFAULT 'REGISTER';
CREATE INDEX IF NOT EXISTS idx_email_codes_email_created ON email_login_codes(email,created_at);
CREATE INDEX IF NOT EXISTS idx_email_codes_expires ON email_login_codes(expires_at);

CREATE TABLE IF NOT EXISTS user_roles (
 user_id BIGINT NOT NULL,
 role_name VARCHAR(40) NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(user_id, role_name)
);

CREATE TABLE IF NOT EXISTS activity_categories (
 id BIGINT PRIMARY KEY,
 name VARCHAR(64) NOT NULL,
 parent_id BIGINT NULL,
 sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS activities (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 title_font VARCHAR(20) NOT NULL DEFAULT 'sans',
 title VARCHAR(200) NOT NULL DEFAULT '',
 cover_url VARCHAR(2048) NOT NULL DEFAULT '',
 category_id BIGINT NULL,
 campus VARCHAR(100) NOT NULL DEFAULT '',
 department VARCHAR(200) NOT NULL DEFAULT '',
 location VARCHAR(500) NOT NULL DEFAULT '',
 organizer_name VARCHAR(200) NOT NULL DEFAULT '',
 summary VARCHAR(10000) NOT NULL DEFAULT '',
 description CLOB NOT NULL DEFAULT '',
 registration_start TIMESTAMP NULL,
 registration_end TIMESTAMP NULL,
 start_time TIMESTAMP NULL,
 end_time TIMESTAMP NULL,
 capacity INT NULL,
 publish_status VARCHAR(20) NOT NULL DEFAULT 'draft',
 view_count INT NOT NULL DEFAULT 0,
 created_by BIGINT NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Upgrade an older local H2 file without deleting the developer's data.
ALTER TABLE activities ADD COLUMN IF NOT EXISTS title_font VARCHAR(20) NOT NULL DEFAULT 'sans';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS cover_url VARCHAR(2048) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS category_id BIGINT NULL;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS campus VARCHAR(100) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS department VARCHAR(200) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS location VARCHAR(500) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS organizer_name VARCHAR(200) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS summary VARCHAR(10000) NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS description CLOB NOT NULL DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS registration_start TIMESTAMP NULL;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS registration_end TIMESTAMP NULL;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS end_time TIMESTAMP NULL;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS capacity INT NULL;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS view_count INT NOT NULL DEFAULT 0;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

CREATE TABLE IF NOT EXISTS activity_registrations (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 activity_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 registration_status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED',
 applicant_name VARCHAR(200) NOT NULL DEFAULT '',
 applicant_email VARCHAR(254) NOT NULL DEFAULT '',
 registered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 cancelled_at TIMESTAMP NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE activity_registrations ADD COLUMN IF NOT EXISTS applicant_name VARCHAR(200) NOT NULL DEFAULT '';
ALTER TABLE activity_registrations ADD COLUMN IF NOT EXISTS applicant_email VARCHAR(254) NOT NULL DEFAULT '';
ALTER TABLE activity_registrations ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP NULL;
ALTER TABLE activity_registrations ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE activity_registrations ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
CREATE UNIQUE INDEX IF NOT EXISTS uk_dev_registration_user_activity
 ON activity_registrations(user_id, activity_id);

-- 通知：报名确认与日程提醒。(user_id, activity_id, dedup_key) 唯一索引保证同一事件只推送一次。
CREATE TABLE IF NOT EXISTS notifications (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 activity_id BIGINT NOT NULL,
 type VARCHAR(40) NOT NULL,
 dedup_key VARCHAR(80) NOT NULL,
 title VARCHAR(200) NOT NULL DEFAULT '',
 content VARCHAR(500) NOT NULL DEFAULT '',
 read_at TIMESTAMP NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dev_notification_dedup
 ON notifications(user_id, activity_id, dedup_key);
CREATE INDEX IF NOT EXISTS idx_dev_notification_user_time
 ON notifications(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_dev_notification_user_read
 ON notifications(user_id, read_at);

MERGE INTO activity_categories (id,name,parent_id,sort_order) KEY(id) VALUES
 (100,'交流体验',NULL,1),
 (101,'讲座',100,1),
 (102,'嘉宾见面会',100,2),
 (103,'主创交流',100,3),
 (104,'文艺体验',100,4),
 (200,'竞赛',NULL,2),
 (201,'学科竞赛',200,1),
 (202,'体育竞赛',200,2),
 (203,'文艺竞赛',200,3),
 (300,'实践服务',NULL,3),
 (301,'志愿服务',300,1),
 (302,'社会实践',300,2),
 (400,'校内兼职',NULL,4),
 (401,'勤工助学',400,1),
 (402,'临时活动协助',400,2);

INSERT INTO users (id,email,name,nickname,user_type,department,account_status)
SELECT seed.id,seed.email,seed.name,seed.nickname,seed.user_type,seed.department,1
FROM (VALUES
 (1,'student1@example.edu.cn','张同学','校园漫游者','STUDENT','计算机科学与技术学院'),
 (2,'teacher@example.edu.cn','李老师','校园同行者','TEACHER','软件工程学院')
) AS seed(id,email,name,nickname,user_type,department)
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id=seed.id OR u.email=seed.email);

INSERT INTO user_roles (user_id,role_name)
SELECT u.id,'USER' FROM users u
WHERE ((u.id=1 AND u.email='student1@example.edu.cn') OR (u.id=2 AND u.email='teacher@example.edu.cn'))
  AND u.account_status=1 AND u.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM user_roles r WHERE r.user_id=u.id AND r.role_name='USER');

MERGE INTO activities (
 id,title_font,title,cover_url,category_id,campus,department,location,organizer_name,
 summary,description,registration_start,registration_end,start_time,end_time,capacity,
 publish_status,created_by,created_at,updated_at
) KEY(id) VALUES (
 9001,'serif','开发环境校园音乐会','/images/campus-music-portrait.webp',104,'普陀校区','',
 '大学生活动中心 · 露天草坪','校学生会 · 校园音乐社','晚风、草坪，还有喜欢的旋律。',
 '晚风、草坪，还有喜欢的旋律。',DATEADD('DAY',-1,CURRENT_TIMESTAMP),
 DATEADD('DAY',5,CURRENT_TIMESTAMP),DATEADD('DAY',7,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',7,CURRENT_TIMESTAMP)),120,'published',2,
 CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9002,'sans','人工智能与科研效率讲座','/images/campus-club-fair.webp',101,'普陀校区','计算机科学与技术学院',
 '理科大楼 A504','学生学术发展中心','介绍文献检索、笔记整理与人工智能的可靠使用方法。','介绍文献检索、笔记整理与人工智能的可靠使用方法。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',3,CURRENT_TIMESTAMP),DATEADD('DAY',5,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',5,CURRENT_TIMESTAMP)),120,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9003,'serif','心理健康与睡眠公开课','/images/campus-music-portrait.webp',101,'普陀校区','心理与认知科学学院',
 '科学会堂报告厅','学生心理健康教育中心','学习适合大学生的睡眠改善方法。','学习适合大学生的睡眠改善方法。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',5,CURRENT_TIMESTAMP),DATEADD('DAY',7,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',7,CURRENT_TIMESTAMP)),160,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9004,'sans','留学申请经验分享讲座','/images/campus-club-fair-portrait.webp',101,'闵行校区','国际教育中心',
 '第一教学楼 1201','国际交流学生协会','分享院校选择、材料准备与时间规划经验。','分享院校选择、材料准备与时间规划经验。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',7,CURRENT_TIMESTAMP),DATEADD('DAY',9,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',9,CURRENT_TIMESTAMP)),100,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9005,'sans','数据分析创新挑战赛','/images/campus-club-fair.webp',201,'普陀校区','统计学院',
 '理科大楼 B201','统计学院学生会','围绕开放校园数据完成可视化分析。','围绕开放校园数据完成可视化分析。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',9,CURRENT_TIMESTAMP),DATEADD('DAY',11,CURRENT_TIMESTAMP),
 DATEADD('HOUR',4,DATEADD('DAY',11,CURRENT_TIMESTAMP)),80,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9006,'kai','校园摄影作品征集','/images/campus-music.webp',203,'闵行校区','传播学院',
 '线上投稿','校园影像工作室','用镜头记录校园生活，入选作品将公开展出。','用镜头记录校园生活，入选作品将公开展出。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',11,CURRENT_TIMESTAMP),DATEADD('DAY',13,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',13,CURRENT_TIMESTAMP)),200,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9007,'sans','数学建模训练赛','/images/campus-club-fair-portrait.webp',201,'闵行校区','数学科学学院',
 '第二教学楼 202','数学建模协会','三人组队完成一天的建模任务。','三人组队完成一天的建模任务。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',13,CURRENT_TIMESTAMP),DATEADD('DAY',15,CURRENT_TIMESTAMP),
 DATEADD('HOUR',6,DATEADD('DAY',15,CURRENT_TIMESTAMP)),90,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9008,'sans','周末飞盘体验赛','/images/campus-volunteers.webp',202,'普陀校区','体育与健康学院',
 '中心草坪','飞盘社','现场教学基础传接盘并进行轻量分组比赛。','现场教学基础传接盘并进行轻量分组比赛。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',15,CURRENT_TIMESTAMP),DATEADD('DAY',17,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',17,CURRENT_TIMESTAMP)),60,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9009,'sans','乒乓球新生杯','/images/campus-club-fair.webp',202,'普陀校区','体育与健康学院',
 '体育馆二楼','校乒乓球协会','面向低年级同学的单打交流赛。','面向低年级同学的单打交流赛。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',17,CURRENT_TIMESTAMP),DATEADD('DAY',19,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',19,CURRENT_TIMESTAMP)),64,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9010,'sans','校园定向越野挑战','/images/campus-volunteers-portrait.webp',202,'闵行校区','体育与健康学院',
 '秋实阁广场','户外运动协会','组队完成校园地标打卡和趣味任务。','组队完成校园地标打卡和趣味任务。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',19,CURRENT_TIMESTAMP),DATEADD('DAY',21,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',21,CURRENT_TIMESTAMP)),100,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9011,'serif','青年校友创业见面会','/images/campus-music-portrait.webp',102,'普陀校区','经济与管理学院',
 '科学会堂 201','校友会','青年校友分享从校园项目到创业团队的经历。','青年校友分享从校园项目到创业团队的经历。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',21,CURRENT_TIMESTAMP),DATEADD('DAY',23,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',23,CURRENT_TIMESTAMP)),90,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9012,'kai','话剧主创交流沙龙','/images/campus-music.webp',103,'闵行校区','中文系',
 '大学生活动中心 204','校园话剧社','围绕剧本改编、舞台调度和角色塑造交流。','围绕剧本改编、舞台调度和角色塑造交流。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',23,CURRENT_TIMESTAMP),DATEADD('DAY',25,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',25,CURRENT_TIMESTAMP)),80,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9013,'sans','社团嘉宾面对面','/images/campus-club-fair-portrait.webp',102,'闵行校区','校团委',
 '大学生活动中心 101','学生社团中心','分享活动策划、招新和团队协作经验。','分享活动策划、招新和团队协作经验。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',25,CURRENT_TIMESTAMP),DATEADD('DAY',27,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',27,CURRENT_TIMESTAMP)),140,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9014,'sans','图书馆整理志愿服务','/images/campus-volunteers.webp',301,'普陀校区','校图书馆',
 '图书馆一楼大厅','校青年志愿者协会','协助完成图书分类、书架整理和读者指引。','协助完成图书分类、书架整理和读者指引。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',27,CURRENT_TIMESTAMP),DATEADD('DAY',29,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',29,CURRENT_TIMESTAMP)),50,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9015,'sans','社区儿童科学课堂','/images/campus-volunteers-portrait.webp',302,'普陀校区','教育学部',
 '校门口集合','科学教育实践队','为社区儿童准备有趣的实验和科普讲解。','为社区儿童准备有趣的实验和科普讲解。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',29,CURRENT_TIMESTAMP),DATEADD('DAY',31,CURRENT_TIMESTAMP),
 DATEADD('HOUR',4,DATEADD('DAY',31,CURRENT_TIMESTAMP)),36,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9016,'sans','校园开放日志愿者招募','/images/campus-volunteers.webp',301,'闵行校区','学生工作部',
 '学生之家 102','校青年志愿者协会','招募咨询、路线引导和会场服务志愿者。','招募咨询、路线引导和会场服务志愿者。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',31,CURRENT_TIMESTAMP),DATEADD('DAY',33,CURRENT_TIMESTAMP),
 DATEADD('HOUR',5,DATEADD('DAY',33,CURRENT_TIMESTAMP)),120,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9017,'serif','草坪民谣音乐会','/images/campus-music.webp',104,'普陀校区','音乐学院',
 '中心草坪','校园音乐社','校园乐队与民谣社团带来户外音乐演出。','校园乐队与民谣社团带来户外音乐演出。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',33,CURRENT_TIMESTAMP),DATEADD('DAY',35,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',35,CURRENT_TIMESTAMP)),300,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9018,'kai','春日水彩体验工作坊','/images/campus-music-portrait.webp',104,'闵行校区','设计学院',
 '美术楼 206','绘画与手作协会','完成一幅校园主题水彩作品，材料统一提供。','完成一幅校园主题水彩作品，材料统一提供。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',35,CURRENT_TIMESTAMP),DATEADD('DAY',37,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',37,CURRENT_TIMESTAMP)),40,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9019,'sans','校园舞蹈展演','/images/campus-music.webp',104,'闵行校区','校团委',
 '大学生活动中心礼堂','大学生艺术团','多个舞蹈社团联合带来学期主题展演。','多个舞蹈社团联合带来学期主题展演。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',37,CURRENT_TIMESTAMP),DATEADD('DAY',39,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',39,CURRENT_TIMESTAMP)),450,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9020,'sans','档案馆勤工助学岗','/images/campus-club-fair.webp',401,'普陀校区','学生资助管理中心',
 '校档案馆','学生资助管理中心','协助材料扫描、文件整理和基础信息录入。','协助材料扫描、文件整理和基础信息录入。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',39,CURRENT_TIMESTAMP),DATEADD('DAY',41,CURRENT_TIMESTAMP),
 DATEADD('HOUR',2,DATEADD('DAY',41,CURRENT_TIMESTAMP)),24,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9021,'sans','毕业季摄影临时协助','/images/campus-club-fair-portrait.webp',402,'普陀校区','学生工作部',
 '科学会堂门厅','校园活动中心','协助活动签到、摄影器材搬运和现场秩序维护。','协助活动签到、摄影器材搬运和现场秩序维护。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',41,CURRENT_TIMESTAMP),DATEADD('DAY',43,CURRENT_TIMESTAMP),
 DATEADD('HOUR',4,DATEADD('DAY',43,CURRENT_TIMESTAMP)),35,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
),(
 9022,'sans','实验室资料整理勤工岗','/images/campus-club-fair.webp',401,'闵行校区','物理与电子科学学院',
 '实验 B 楼 312','学生资助管理中心','协助实验记录归档、耗材清点与公共资料整理。','协助实验记录归档、耗材清点与公共资料整理。',
 DATEADD('DAY',-1,CURRENT_TIMESTAMP),DATEADD('DAY',43,CURRENT_TIMESTAMP),DATEADD('DAY',45,CURRENT_TIMESTAMP),
 DATEADD('HOUR',3,DATEADD('DAY',45,CURRENT_TIMESTAMP)),30,'published',2,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
);
