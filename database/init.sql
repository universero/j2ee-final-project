-- 校园活动发现与个人计划平台
-- MySQL 8.0.16+ 完整初始化脚本
--
-- 说明：
-- 1. 本文件是开发和课程演示环境的“从零建库”脚本。
-- 2. 执行时会删除 campus_activity 中的同名业务表及其中数据，请勿用于生产数据库。
-- 3. 活动字段与当前前端契约保持一致；草稿允许不完整，发布活动必须满足完整性检查。

SET NAMES utf8mb4;
SET time_zone = '+08:00';

CREATE DATABASE IF NOT EXISTS campus_activity
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE campus_activity;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS activity_registrations;
DROP TABLE IF EXISTS activities;
DROP TABLE IF EXISTS activity_categories;
DROP TABLE IF EXISTS email_login_codes;
DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS student_credentials;
DROP TABLE IF EXISTS users;
SET FOREIGN_KEY_CHECKS = 1;

-- 用户资料。account_status=1 表示正常，account_status=0 表示禁用。
CREATE TABLE users (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户主键',
  email VARCHAR(191) NOT NULL COMMENT '登录邮箱，按当前排序规则忽略大小写唯一',
  name VARCHAR(50) NOT NULL DEFAULT '' COMMENT '姓名或昵称',
  nickname VARCHAR(50) NOT NULL DEFAULT '' COMMENT '昵称',
  student_no VARCHAR(50) NULL COMMENT '学号或工号',
  deleted_at DATETIME(3) NULL COMMENT '注销时间',
  avatar_url VARCHAR(500) NULL COMMENT '头像 URL',
  user_type VARCHAR(20) NOT NULL DEFAULT 'STUDENT' COMMENT 'STUDENT 或 TEACHER',
  department VARCHAR(100) NULL COMMENT '院系',
  account_status TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常，0 禁用',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_email (email),
  KEY idx_users_name (name),
  CONSTRAINT chk_users_user_type
    CHECK (user_type IN ('STUDENT', 'TEACHER')),
  CONSTRAINT chk_users_account_status
    CHECK (account_status IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '用户资料';

-- 用户可以同时拥有普通用户和一种或多种管理角色。
CREATE TABLE user_roles (
  user_id BIGINT UNSIGNED NOT NULL COMMENT '用户主键',
  role_name VARCHAR(40) NOT NULL COMMENT '权限角色',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (user_id, role_name),
  KEY idx_user_roles_role_name (role_name),
  CONSTRAINT fk_user_roles_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT chk_user_roles_role_name
    CHECK (role_name IN (
      'USER',
      'SYSTEM_ADMIN',
      'SCHOOL_ACTIVITY_ADMIN',
      'COLLEGE_ACTIVITY_ADMIN',
      'CLUB_ACTIVITY_ADMIN'
    ))
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '用户角色';

CREATE TABLE student_credentials (
  user_id BIGINT UNSIGNED NOT NULL,
  student_no VARCHAR(50) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_student_credentials_student_no (student_no),
  CONSTRAINT fk_student_credentials_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 邮箱验证码只保存 HMAC 摘要。
CREATE TABLE email_login_codes (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  email VARCHAR(191) NOT NULL COMMENT '接收验证码的邮箱',
  purpose VARCHAR(8) NOT NULL DEFAULT 'REGISTER' COMMENT 'REGISTER 或 LOGIN',
  code_hash CHAR(64) NOT NULL COMMENT '服务端 HMAC-SHA256 摘要',
  expires_at DATETIME(3) NOT NULL COMMENT '过期时间',
  used_at DATETIME(3) NULL COMMENT '使用时间；非空表示已使用',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_email_codes_email_created (email, created_at),
  KEY idx_email_codes_expires (expires_at)
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '邮箱验证码';

-- 两级固定分类：父分类用于分组，活动必须选择一个叶子分类。
CREATE TABLE activity_categories (
  id BIGINT UNSIGNED NOT NULL COMMENT '固定分类 ID',
  name VARCHAR(64) NOT NULL COMMENT '分类名称',
  parent_id BIGINT UNSIGNED NULL COMMENT '父分类；NULL 表示顶级分类',
  sort_order INT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_activity_categories_parent_name (parent_id, name),
  KEY idx_activity_categories_parent (parent_id),
  CONSTRAINT fk_activity_categories_parent
    FOREIGN KEY (parent_id) REFERENCES activity_categories (id)
    ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动分类';

-- 活动主表。
-- draft 允许部分字段为空；published 必须通过下方完整性 CHECK。
CREATE TABLE activities (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '活动主键',
  title_font VARCHAR(20) NOT NULL DEFAULT 'sans' COMMENT 'sans、serif 或 kai',
  title VARCHAR(200) NOT NULL DEFAULT '' COMMENT '活动名称',
  cover_url VARCHAR(2048) NOT NULL DEFAULT '' COMMENT '活动封面 URL',
  category_id BIGINT UNSIGNED NULL COMMENT '叶子分类 ID',
  campus VARCHAR(100) NOT NULL DEFAULT '' COMMENT '校区',
  department VARCHAR(200) NOT NULL DEFAULT '' COMMENT '院系；兼容旧接口，可为空字符串',
  location VARCHAR(500) NOT NULL DEFAULT '' COMMENT '具体地点',
  organizer_name VARCHAR(200) NOT NULL DEFAULT '' COMMENT '举办方显示名称',
  summary VARCHAR(10000) NOT NULL DEFAULT '' COMMENT '活动简介',
  description TEXT NOT NULL COMMENT '兼容详情接口，当前前端通常与 summary 同步',
  registration_start DATETIME(3) NULL COMMENT '报名开始时间',
  registration_end DATETIME(3) NULL COMMENT '报名截止时间',
  start_time DATETIME(3) NULL COMMENT '活动开始时间',
  end_time DATETIME(3) NULL COMMENT '活动结束时间',
  capacity INT UNSIGNED NULL COMMENT '人数上限；发布时必填',
  publish_status VARCHAR(20) NOT NULL DEFAULT 'draft'
    COMMENT 'draft、published、offline 或 cancelled',
  view_count INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '浏览次数，可用于热门排序',
  created_by BIGINT UNSIGNED NOT NULL COMMENT '创建者用户主键',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_activities_creator_status (created_by, publish_status, updated_at),
  KEY idx_activities_public_time (publish_status, start_time),
  KEY idx_activities_category_time (category_id, start_time),
  KEY idx_activities_campus_time (campus, start_time),
  KEY idx_activities_hot (publish_status, view_count),
  CONSTRAINT fk_activities_category
    FOREIGN KEY (category_id) REFERENCES activity_categories (id)
    ON DELETE RESTRICT,
  CONSTRAINT fk_activities_creator
    FOREIGN KEY (created_by) REFERENCES users (id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT chk_activities_title_font
    CHECK (title_font IN ('sans', 'serif', 'kai')),
  CONSTRAINT chk_activities_publish_status
    CHECK (publish_status IN ('draft', 'published', 'offline', 'cancelled')),
  CONSTRAINT chk_activities_capacity
    CHECK (capacity IS NULL OR capacity BETWEEN 1 AND 100000),
  CONSTRAINT chk_activities_published_complete
    CHECK (
      publish_status <> 'published'
      OR (
        CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 200
        AND CHAR_LENGTH(TRIM(cover_url)) BETWEEN 1 AND 2048
        AND category_id IS NOT NULL
        AND CHAR_LENGTH(TRIM(campus)) BETWEEN 1 AND 100
        AND CHAR_LENGTH(TRIM(location)) BETWEEN 1 AND 500
        AND CHAR_LENGTH(TRIM(organizer_name)) BETWEEN 1 AND 200
        AND capacity IS NOT NULL
        AND registration_start IS NOT NULL
        AND registration_end IS NOT NULL
        AND start_time IS NOT NULL
        AND end_time IS NOT NULL
        AND registration_start < registration_end
        AND registration_end <= start_time
        AND start_time < end_time
      )
    )
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '校园活动';

-- 一名用户对同一活动最多一条报名记录；取消后复用原记录重新报名。
CREATE TABLE activity_registrations (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '报名记录主键',
  user_id BIGINT UNSIGNED NOT NULL COMMENT '报名用户主键',
  activity_id BIGINT UNSIGNED NOT NULL COMMENT '活动主键',
  registration_status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED'
    COMMENT 'CONFIRMED 或 CANCELLED',
  applicant_name VARCHAR(200) NOT NULL COMMENT '报名时姓名快照',
  applicant_email VARCHAR(254) NOT NULL COMMENT '报名时邮箱快照',
  registered_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近一次报名时间',
  cancelled_at DATETIME(3) NULL COMMENT '最近一次取消时间',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_activity_registrations_user_activity (user_id, activity_id),
  KEY idx_activity_registrations_activity_status (activity_id, registration_status),
  KEY idx_activity_registrations_user_status (user_id, registration_status),
  CONSTRAINT fk_activity_registrations_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_activity_registrations_activity
    FOREIGN KEY (activity_id) REFERENCES activities (id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT chk_activity_registrations_status
    CHECK (registration_status IN ('CONFIRMED', 'CANCELLED')),
  CONSTRAINT chk_activity_registrations_cancelled_at
    CHECK (
      (registration_status = 'CONFIRMED' AND cancelled_at IS NULL)
      OR (registration_status = 'CANCELLED' AND cancelled_at IS NOT NULL)
    )
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动报名关系';

-- 活动通知：报名确认与日程提醒。(user_id, activity_id, dedup_key) 唯一保证同一事件只推送一次。
CREATE TABLE notifications (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '通知主键',
  user_id BIGINT UNSIGNED NOT NULL COMMENT '接收用户主键',
  activity_id BIGINT UNSIGNED NOT NULL COMMENT '关联活动主键',
  type VARCHAR(40) NOT NULL COMMENT 'REGISTRATION / REMINDER_DAY / REMINDER_HOUR',
  dedup_key VARCHAR(80) NOT NULL COMMENT '同一事件只推送一次的去重键',
  title VARCHAR(200) NOT NULL COMMENT '活动标题快照',
  content VARCHAR(500) NOT NULL COMMENT '通知内容',
  read_at DATETIME(3) NULL COMMENT '已读时间，NULL 表示未读',
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
    ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_notifications_dedup (user_id, activity_id, dedup_key),
  KEY idx_notifications_user_time (user_id, created_at),
  KEY idx_notifications_user_read (user_id, read_at)
) ENGINE = InnoDB
  DEFAULT CHARACTER SET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动通知';

-- 固定分类种子；ID 与 frontend/src/constants/activityCategories.ts 保持一致。
INSERT INTO activity_categories (id, name, parent_id, sort_order)
VALUES
  (100, '交流体验', NULL, 1),
  (101, '讲座', 100, 1),
  (102, '嘉宾见面会', 100, 2),
  (103, '主创交流', 100, 3),
  (104, '文艺体验', 100, 4),
  (200, '竞赛', NULL, 2),
  (201, '学科竞赛', 200, 1),
  (202, '体育竞赛', 200, 2),
  (203, '文艺竞赛', 200, 3),
  (300, '实践服务', NULL, 3),
  (301, '志愿服务', 300, 1),
  (302, '社会实践', 300, 2),
  (400, '校内兼职', NULL, 4),
  (401, '勤工助学', 400, 1),
  (402, '临时活动协助', 400, 2);

-- 15 名演示用户。
INSERT INTO users
  (id, email, name, avatar_url, user_type, department, account_status)
VALUES
  (1, 'student1@example.edu.cn', '张同学', NULL, 'STUDENT', '计算机科学与技术学院', 1),
  (2, 'organizer@example.edu.cn', '校园活动中心', NULL, 'TEACHER', '学生工作部', 1),
  (3, 'admin@example.edu.cn', '系统管理员', NULL, 'TEACHER', '信息化办公室', 1),
  (4, 'teacher.li@example.edu.cn', '李老师', NULL, 'TEACHER', '计算机科学与技术学院', 1),
  (5, 'club.wang@example.edu.cn', '王同学', NULL, 'STUDENT', '传播学院', 1),
  (6, 'student2@example.edu.cn', '陈同学', NULL, 'STUDENT', '软件工程学院', 1),
  (7, 'student3@example.edu.cn', '赵同学', NULL, 'STUDENT', '经济与管理学院', 1),
  (8, 'student4@example.edu.cn', '孙同学', NULL, 'STUDENT', '外语学院', 1),
  (9, 'student5@example.edu.cn', '周同学', NULL, 'STUDENT', '体育与健康学院', 1),
  (10, 'student6@example.edu.cn', '吴同学', NULL, 'STUDENT', '设计学院', 1),
  (11, 'student7@example.edu.cn', '郑同学', NULL, 'STUDENT', '数据科学与工程学院', 1),
  (12, 'student8@example.edu.cn', '何同学', NULL, 'STUDENT', '教育学部', 1),
  (13, 'student9@example.edu.cn', '林同学', NULL, 'STUDENT', '音乐学院', 1),
  (14, 'student10@example.edu.cn', '杨同学', NULL, 'STUDENT', '数学科学学院', 1),
  (15, 'teacher.huang@example.edu.cn', '黄老师', NULL, 'TEACHER', '物理与电子科学学院', 1);

INSERT INTO user_roles (user_id, role_name)
VALUES
  (1, 'USER'),
  (2, 'USER'),
  (2, 'SCHOOL_ACTIVITY_ADMIN'),
  (3, 'USER'),
  (3, 'SYSTEM_ADMIN'),
  (4, 'USER'),
  (4, 'COLLEGE_ACTIVITY_ADMIN'),
  (5, 'USER'),
  (5, 'CLUB_ACTIVITY_ADMIN'),
  (6, 'USER'),
  (7, 'USER'),
  (8, 'USER'),
  (9, 'USER'),
  (10, 'USER'),
  (11, 'USER'),
  (12, 'USER'),
  (13, 'USER'),
  (14, 'USER'),
  (15, 'USER');

-- 37 个活动：35 个已发布，2 个草稿。新增活动使用相对时间，长期保持可报名、可筛选。
INSERT INTO activities
  (id, title_font, title, cover_url, category_id, campus, department, location,
   organizer_name, summary, description, registration_start, registration_end,
   start_time, end_time, capacity, publish_status, view_count, created_by)
VALUES
  (
    1001, 'sans', '生成式人工智能校园讲座',
    'https://placehold.co/1200x630?text=Campus+AI+Lecture', 101, '闵行校区',
    '计算机科学与技术学院', '信息楼 101 报告厅', '校园活动中心',
    '从基本原理到学习路线，认识生成式人工智能在校园中的应用。',
    '从基本原理到学习路线，认识生成式人工智能在校园中的应用。',
    '2026-11-28 09:00:00.000', '2026-12-05 17:00:00.000',
    '2026-12-05 18:30:00.000', '2026-12-05 20:30:00.000',
    120, 'published', 86, 2
  ),
  (
    1002, 'sans', '校园夜跑挑战赛',
    'https://placehold.co/1200x630?text=Campus+Night+Run', 202, '中北校区',
    '体育与健康学院', '田径场东门', '校学生会体育部',
    '面向零基础同学的轻松夜跑挑战，现场分组并提供热身指导。',
    '面向零基础同学的轻松夜跑挑战，现场分组并提供热身指导。',
    '2026-11-28 09:00:00.000', '2026-12-10 17:00:00.000',
    '2026-12-10 19:00:00.000', '2026-12-10 21:00:00.000',
    80, 'published', 52, 2
  ),
  (
    1003, 'sans', '冬季志愿服务招募',
    '/images/campus-volunteers.webp', 301, '闵行校区', '青年志愿者协会',
    '大学生活动中心', '青年志愿者协会',
    '招募校园开放日引导志愿者，完成培训后统一排班。',
    '招募校园开放日引导志愿者，完成培训后统一排班。',
    '2026-11-28 09:00:00.000', '2026-12-14 20:00:00.000',
    '2026-12-15 13:00:00.000', '2026-12-15 17:00:00.000',
    60, 'published', 41, 2
  ),
  (
    1004, 'serif', '校园歌手冬日音乐节',
    '/images/campus-music.webp', 104, '中北校区', '音乐学院', '大礼堂',
    '校园音乐社', '晚风、舞台与校园乐队，一起度过冬日音乐之夜。',
    '晚风、舞台与校园乐队，一起度过冬日音乐之夜。',
    '2026-11-20 09:00:00.000', '2026-12-18 18:00:00.000',
    '2026-12-20 18:30:00.000', '2026-12-20 21:00:00.000',
    500, 'published', 138, 5
  ),
  (
    1005, 'sans', '程序设计新生挑战赛',
    'https://placehold.co/1200x630?text=Programming+Contest', 201, '闵行校区',
    '计算机科学与技术学院', '实验 A 楼 201', '计算机科学与技术学院',
    '面向低年级同学的个人编程比赛，覆盖基础算法和数据结构。',
    '面向低年级同学的个人编程比赛，覆盖基础算法和数据结构。',
    '2026-11-18 09:00:00.000', '2026-12-10 20:00:00.000',
    '2026-12-12 13:30:00.000', '2026-12-12 17:30:00.000',
    100, 'published', 95, 4
  ),
  (
    1006, 'sans', '校园羽毛球友谊赛',
    'https://placehold.co/1200x630?text=Badminton+Match', 202, '中北校区',
    '体育与健康学院', '大学生活动中心体育馆', '校学生会体育部',
    '自由组队参加双打比赛，活动以交流和体验为主。',
    '自由组队参加双打比赛，活动以交流和体验为主。',
    '2026-11-20 09:00:00.000', '2026-12-04 17:00:00.000',
    '2026-12-06 14:00:00.000', '2026-12-06 17:00:00.000',
    64, 'published', 74, 2
  ),
  (
    1007, 'serif', '校友嘉宾职业分享会',
    'https://placehold.co/1200x630?text=Alumni+Meetup', 102, '闵行校区',
    '软件工程学院', '信息楼 203', '软件工程学院校友会',
    '邀请校友分享从校园到技术行业的成长经历与职业选择。',
    '邀请校友分享从校园到技术行业的成长经历与职业选择。',
    '2026-11-22 09:00:00.000', '2026-12-07 17:00:00.000',
    '2026-12-08 18:30:00.000', '2026-12-08 20:30:00.000',
    90, 'published', 63, 4
  ),
  (
    1008, 'kai', '校园纪录片主创交流',
    'https://placehold.co/1200x630?text=Documentary+Talk', 103, '中北校区',
    '传播学院', '图书馆报告厅', '校园影像工作室',
    '纪录片主创团队分享选题、拍摄和剪辑背后的故事。',
    '纪录片主创团队分享选题、拍摄和剪辑背后的故事。',
    '2026-11-25 09:00:00.000', '2026-12-02 20:00:00.000',
    '2026-12-03 14:00:00.000', '2026-12-03 16:00:00.000',
    300, 'published', 155, 5
  ),
  (
    1009, 'serif', '城市文化田野实践',
    'https://placehold.co/1200x630?text=City+Field+Study', 302, '中北校区',
    '社会发展学院', '校门口集合', '城市文化实践小组',
    '走访历史街区，通过观察、访谈和影像记录完成一次田野实践。',
    '走访历史街区，通过观察、访谈和影像记录完成一次田野实践。',
    '2026-11-21 09:00:00.000', '2026-12-05 20:00:00.000',
    '2026-12-07 09:00:00.000', '2026-12-07 16:30:00.000',
    30, 'published', 47, 5
  ),
  (
    1010, 'sans', '校园河道清洁志愿行动',
    '/images/campus-volunteers-portrait.webp', 301, '闵行校区',
    '青年志愿者协会', '樱桃河畔集合点', '青年志愿者协会',
    '分组完成沿岸垃圾清理和环保宣传，工具由主办方提供。',
    '分组完成沿岸垃圾清理和环保宣传，工具由主办方提供。',
    '2026-11-22 09:00:00.000', '2026-12-11 18:00:00.000',
    '2026-12-13 08:30:00.000', '2026-12-13 11:30:00.000',
    80, 'published', 89, 2
  ),
  (
    1011, 'sans', '图书馆勤工助学岗说明会',
    'https://placehold.co/1200x630?text=Library+Part-time', 401, '闵行校区',
    '学生资助管理中心', '图书馆一楼培训室', '学生资助管理中心',
    '介绍图书整理、读者服务等岗位内容、排班方式和报名要求。',
    '介绍图书整理、读者服务等岗位内容、排班方式和报名要求。',
    '2026-11-10 09:00:00.000', '2026-11-23 20:00:00.000',
    '2026-11-25 18:30:00.000', '2026-11-25 20:00:00.000',
    120, 'published', 122, 4
  ),
  (
    1012, 'sans', '校园开放日临时协助招募',
    '/images/campus-club-fair.webp', 402, '中北校区', '学生工作部',
    '大学生活动中心 302', '校园活动中心',
    '招募现场引导和物资协助同学，活动开始前统一培训。',
    '招募现场引导和物资协助同学，活动开始前统一培训。',
    '2026-11-20 09:00:00.000', '2026-11-30 17:00:00.000',
    '2026-11-30 18:00:00.000', '2026-12-01 00:00:00.000',
    50, 'published', 176, 2
  ),
  (
    1013, 'kai', '校园创意短片大赛',
    'https://placehold.co/1200x630?text=Short+Film+Contest', 203, '闵行校区',
    '传播学院', '线上投稿', '传播学院',
    '围绕校园生活完成三分钟以内的原创短片，优秀作品参加展映。',
    '围绕校园生活完成三分钟以内的原创短片，优秀作品参加展映。',
    '2026-11-18 09:00:00.000', '2026-12-16 23:59:00.000',
    '2026-12-18 18:30:00.000', '2026-12-18 21:00:00.000',
    200, 'published', 201, 4
  ),
  (
    1014, 'sans', '冬季篮球三对三挑战赛',
    'https://placehold.co/1200x630?text=3v3+Basketball', 202, '闵行校区',
    '体育与健康学院', '西区篮球场', '校学生会体育部',
    '三人一队进行小组循环赛，报名时填写队伍名称。',
    '三人一队进行小组循环赛，报名时填写队伍名称。',
    '2026-11-24 09:00:00.000', '2026-12-17 18:00:00.000',
    '2026-12-19 13:00:00.000', '2026-12-19 18:00:00.000',
    96, 'published', 110, 2
  ),
  (
    1015, 'sans', '春季社团招新策划会', '/images/campus-club-fair-portrait.webp',
    103, '中北校区', '', '大学生活动中心 205', '绿色校园社',
    '社团内部讨论下一学期招新主题、物料和现场分工。',
    '社团内部讨论下一学期招新主题、物料和现场分工。',
    NULL, NULL, NULL, NULL, NULL, 'draft', 0, 5
  ),
  (
    1016, 'kai', '民乐社新年音乐会', '/images/campus-music-portrait.webp',
    104, '中北校区', '音乐学院', '音乐厅', '大学生民乐团',
    '民乐社年度汇报演出，目前节目单仍在编辑中。',
    '民乐社年度汇报演出，目前节目单仍在编辑中。',
    '2026-12-01 09:00:00.000', '2026-12-28 20:00:00.000',
    '2026-12-31 19:00:00.000', '2026-12-31 21:00:00.000',
    400, 'draft', 0, 5
  ),
  (
    1017, 'sans', '人工智能与科研效率讲座', '/images/campus-club-fair.webp',
    101, '普陀校区', '计算机科学与技术学院', '理科大楼 A504', '学生学术发展中心',
    '介绍文献检索、笔记整理与生成式人工智能的可靠使用方法。',
    '介绍文献检索、笔记整理与生成式人工智能的可靠使用方法。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 3 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 5 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 5 DAY), INTERVAL 2 HOUR),
    120, 'published', 32, 2
  ),
  (
    1018, 'serif', '心理健康与睡眠公开课', '/images/campus-music-portrait.webp',
    101, '普陀校区', '心理与认知科学学院', '科学会堂报告厅', '学生心理健康教育中心',
    '从作息、压力和注意力出发，学习适合大学生的睡眠改善方法。',
    '从作息、压力和注意力出发，学习适合大学生的睡眠改善方法。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 5 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 7 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 7 DAY), INTERVAL 2 HOUR),
    160, 'published', 46, 4
  ),
  (
    1019, 'sans', '留学申请经验分享讲座', '/images/campus-club-fair-portrait.webp',
    101, '闵行校区', '国际教育中心', '第一教学楼 1201', '国际交流学生协会',
    '高年级同学分享院校选择、材料准备与时间规划经验。',
    '高年级同学分享院校选择、材料准备与时间规划经验。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 7 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 9 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 9 DAY), INTERVAL 2 HOUR),
    100, 'published', 25, 2
  ),
  (
    1020, 'sans', '数据分析创新挑战赛', '/images/campus-club-fair.webp',
    201, '普陀校区', '统计学院', '理科大楼 B201', '统计学院学生会',
    '围绕开放校园数据完成可视化分析并进行现场展示。',
    '围绕开放校园数据完成可视化分析并进行现场展示。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 9 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 11 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 11 DAY), INTERVAL 4 HOUR),
    80, 'published', 58, 4
  ),
  (
    1021, 'kai', '校园摄影作品征集', '/images/campus-music.webp',
    203, '闵行校区', '传播学院', '线上投稿', '校园影像工作室',
    '用镜头记录校园生活，入选作品将在图书馆公共空间展出。',
    '用镜头记录校园生活，入选作品将在图书馆公共空间展出。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 11 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 13 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 13 DAY), INTERVAL 3 HOUR),
    200, 'published', 64, 5
  ),
  (
    1022, 'sans', '数学建模训练赛', '/images/campus-club-fair-portrait.webp',
    201, '闵行校区', '数学科学学院', '第二教学楼 202', '数学建模协会',
    '三人组队完成一天的建模任务，为正式竞赛积累实战经验。',
    '三人组队完成一天的建模任务，为正式竞赛积累实战经验。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 13 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 15 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 15 DAY), INTERVAL 6 HOUR),
    90, 'published', 71, 4
  ),
  (
    1023, 'sans', '周末飞盘体验赛', '/images/campus-volunteers.webp',
    202, '普陀校区', '体育与健康学院', '中心草坪', '飞盘社',
    '无需经验，现场教学基础传接盘并进行轻量分组比赛。',
    '无需经验，现场教学基础传接盘并进行轻量分组比赛。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 15 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 17 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 17 DAY), INTERVAL 2 HOUR),
    60, 'published', 44, 2
  ),
  (
    1024, 'sans', '乒乓球新生杯', '/images/campus-club-fair.webp',
    202, '普陀校区', '体育与健康学院', '体育馆二楼', '校乒乓球协会',
    '面向低年级同学的单打交流赛，按水平随机分组。',
    '面向低年级同学的单打交流赛，按水平随机分组。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 17 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 19 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 19 DAY), INTERVAL 3 HOUR),
    64, 'published', 37, 2
  ),
  (
    1025, 'sans', '校园定向越野挑战', '/images/campus-volunteers-portrait.webp',
    202, '闵行校区', '体育与健康学院', '秋实阁广场', '户外运动协会',
    '两人组队完成校园地标打卡和趣味任务，适合初次体验。',
    '两人组队完成校园地标打卡和趣味任务，适合初次体验。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 19 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 21 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 21 DAY), INTERVAL 3 HOUR),
    100, 'published', 83, 2
  ),
  (
    1026, 'serif', '青年校友创业见面会', '/images/campus-music-portrait.webp',
    102, '普陀校区', '经济与管理学院', '科学会堂 201', '校友会',
    '青年校友分享从校园项目到创业团队的真实经历。',
    '青年校友分享从校园项目到创业团队的真实经历。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 21 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 23 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 23 DAY), INTERVAL 2 HOUR),
    90, 'published', 49, 4
  ),
  (
    1027, 'kai', '话剧主创交流沙龙', '/images/campus-music.webp',
    103, '闵行校区', '中文系', '大学生活动中心 204', '校园话剧社',
    '主创团队围绕剧本改编、舞台调度和角色塑造进行交流。',
    '主创团队围绕剧本改编、舞台调度和角色塑造进行交流。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 23 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 25 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 25 DAY), INTERVAL 2 HOUR),
    80, 'published', 61, 5
  ),
  (
    1028, 'sans', '社团嘉宾面对面', '/images/campus-club-fair-portrait.webp',
    102, '闵行校区', '校团委', '大学生活动中心 101', '学生社团中心',
    '多位优秀社团负责人分享活动策划、招新和团队协作经验。',
    '多位优秀社团负责人分享活动策划、招新和团队协作经验。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 25 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 27 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 27 DAY), INTERVAL 2 HOUR),
    140, 'published', 55, 5
  ),
  (
    1029, 'sans', '图书馆整理志愿服务', '/images/campus-volunteers.webp',
    301, '普陀校区', '校图书馆', '图书馆一楼大厅', '校青年志愿者协会',
    '协助完成图书分类、书架整理和读者路线指引。',
    '协助完成图书分类、书架整理和读者路线指引。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 27 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 29 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 29 DAY), INTERVAL 3 HOUR),
    50, 'published', 39, 2
  ),
  (
    1030, 'sans', '社区儿童科学课堂', '/images/campus-volunteers-portrait.webp',
    302, '普陀校区', '教育学部', '校门口集合', '科学教育实践队',
    '为社区儿童准备简单有趣的物理实验和科普讲解。',
    '为社区儿童准备简单有趣的物理实验和科普讲解。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 29 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 31 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 31 DAY), INTERVAL 4 HOUR),
    36, 'published', 48, 2
  ),
  (
    1031, 'sans', '校园开放日志愿者招募', '/images/campus-volunteers.webp',
    301, '闵行校区', '学生工作部', '学生之家 102', '校青年志愿者协会',
    '招募咨询、路线引导和会场服务志愿者，并提供岗前培训。',
    '招募咨询、路线引导和会场服务志愿者，并提供岗前培训。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 31 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 33 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 33 DAY), INTERVAL 5 HOUR),
    120, 'published', 77, 2
  ),
  (
    1032, 'serif', '草坪民谣音乐会', '/images/campus-music.webp',
    104, '普陀校区', '音乐学院', '中心草坪', '校园音乐社',
    '校园乐队与民谣社团带来轻松的户外音乐演出。',
    '校园乐队与民谣社团带来轻松的户外音乐演出。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 33 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 35 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 35 DAY), INTERVAL 3 HOUR),
    300, 'published', 118, 5
  ),
  (
    1033, 'kai', '春日水彩体验工作坊', '/images/campus-music-portrait.webp',
    104, '闵行校区', '设计学院', '美术楼 206', '绘画与手作协会',
    '从基础配色开始完成一幅校园主题水彩作品，材料统一提供。',
    '从基础配色开始完成一幅校园主题水彩作品，材料统一提供。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 35 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 37 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 37 DAY), INTERVAL 2 HOUR),
    40, 'published', 72, 5
  ),
  (
    1034, 'sans', '校园舞蹈展演', '/images/campus-music.webp',
    104, '闵行校区', '校团委', '大学生活动中心礼堂', '大学生艺术团',
    '街舞、民族舞与现代舞社团联合带来学期主题展演。',
    '街舞、民族舞与现代舞社团联合带来学期主题展演。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 37 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 39 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 39 DAY), INTERVAL 3 HOUR),
    450, 'published', 135, 5
  ),
  (
    1035, 'sans', '档案馆勤工助学岗', '/images/campus-club-fair.webp',
    401, '普陀校区', '学生资助管理中心', '校档案馆', '学生资助管理中心',
    '协助材料扫描、文件整理和基础信息录入，提供岗前培训。',
    '协助材料扫描、文件整理和基础信息录入，提供岗前培训。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 39 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 41 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 41 DAY), INTERVAL 2 HOUR),
    24, 'published', 29, 4
  ),
  (
    1036, 'sans', '毕业季摄影临时协助', '/images/campus-club-fair-portrait.webp',
    402, '普陀校区', '学生工作部', '科学会堂门厅', '校园活动中心',
    '协助毕业活动签到、摄影器材搬运和现场秩序维护。',
    '协助毕业活动签到、摄影器材搬运和现场秩序维护。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 41 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 43 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 43 DAY), INTERVAL 4 HOUR),
    35, 'published', 34, 4
  ),
  (
    1037, 'sans', '实验室资料整理勤工岗', '/images/campus-club-fair.webp',
    401, '闵行校区', '物理与电子科学学院', '实验 B 楼 312', '学生资助管理中心',
    '协助实验记录归档、耗材清点与公共资料整理。',
    '协助实验记录归档、耗材清点与公共资料整理。',
    DATE_SUB(CURRENT_TIMESTAMP(3), INTERVAL 1 DAY), DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 43 DAY),
    DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 45 DAY), DATE_ADD(DATE_ADD(CURRENT_TIMESTAMP(3), INTERVAL 45 DAY), INTERVAL 3 HOUR),
    30, 'published', 27, 4
  );

-- 40 条报名关系：38 条有效报名，2 条已取消。
INSERT INTO activity_registrations
  (id, user_id, activity_id, registration_status, applicant_name, applicant_email,
   registered_at, cancelled_at)
VALUES
  (5001, 1, 1001, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-28 10:30:00.000', NULL),
  (5002, 6, 1001, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-28 11:10:00.000', NULL),
  (5003, 7, 1001, 'CONFIRMED', '赵同学', 'student3@example.edu.cn', '2026-11-28 12:05:00.000', NULL),
  (5004, 1, 1002, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-28 10:35:00.000', NULL),
  (5005, 8, 1002, 'CONFIRMED', '孙同学', 'student4@example.edu.cn', '2026-11-28 13:20:00.000', NULL),
  (5006, 9, 1002, 'CANCELLED', '周同学', 'student5@example.edu.cn', '2026-11-28 14:00:00.000', '2026-11-28 16:15:00.000'),
  (5007, 6, 1003, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-28 10:50:00.000', NULL),
  (5008, 10, 1003, 'CONFIRMED', '吴同学', 'student6@example.edu.cn', '2026-11-28 12:30:00.000', NULL),
  (5009, 11, 1003, 'CONFIRMED', '郑同学', 'student7@example.edu.cn', '2026-11-28 15:10:00.000', NULL),
  (5010, 1, 1004, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-24 18:00:00.000', NULL),
  (5011, 7, 1004, 'CONFIRMED', '赵同学', 'student3@example.edu.cn', '2026-11-25 09:30:00.000', NULL),
  (5012, 12, 1004, 'CONFIRMED', '何同学', 'student8@example.edu.cn', '2026-11-26 11:45:00.000', NULL),
  (5013, 13, 1004, 'CONFIRMED', '林同学', 'student9@example.edu.cn', '2026-11-27 20:10:00.000', NULL),
  (5014, 6, 1005, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-22 10:00:00.000', NULL),
  (5015, 8, 1005, 'CONFIRMED', '孙同学', 'student4@example.edu.cn', '2026-11-23 14:20:00.000', NULL),
  (5016, 14, 1005, 'CONFIRMED', '杨同学', 'student10@example.edu.cn', '2026-11-24 16:30:00.000', NULL),
  (5017, 12, 1005, 'CANCELLED', '何同学', 'student8@example.edu.cn', '2026-11-25 12:00:00.000', '2026-11-27 09:00:00.000'),
  (5018, 1, 1006, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-25 10:20:00.000', NULL),
  (5019, 9, 1006, 'CONFIRMED', '周同学', 'student5@example.edu.cn', '2026-11-26 17:40:00.000', NULL),
  (5020, 6, 1007, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-24 13:00:00.000', NULL),
  (5021, 10, 1007, 'CONFIRMED', '吴同学', 'student6@example.edu.cn', '2026-11-27 19:30:00.000', NULL),
  (5022, 1, 1008, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-28 09:10:00.000', NULL),
  (5023, 7, 1008, 'CONFIRMED', '赵同学', 'student3@example.edu.cn', '2026-11-28 09:20:00.000', NULL),
  (5024, 11, 1008, 'CONFIRMED', '郑同学', 'student7@example.edu.cn', '2026-11-28 09:45:00.000', NULL),
  (5025, 13, 1008, 'CONFIRMED', '林同学', 'student9@example.edu.cn', '2026-11-28 10:15:00.000', NULL),
  (5026, 8, 1009, 'CONFIRMED', '孙同学', 'student4@example.edu.cn', '2026-11-23 15:00:00.000', NULL),
  (5027, 14, 1009, 'CONFIRMED', '杨同学', 'student10@example.edu.cn', '2026-11-26 18:30:00.000', NULL),
  (5028, 6, 1010, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-24 08:30:00.000', NULL),
  (5029, 9, 1010, 'CONFIRMED', '周同学', 'student5@example.edu.cn', '2026-11-25 12:10:00.000', NULL),
  (5030, 12, 1010, 'CONFIRMED', '何同学', 'student8@example.edu.cn', '2026-11-28 17:00:00.000', NULL),
  (5031, 1, 1011, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-15 14:00:00.000', NULL),
  (5032, 10, 1011, 'CONFIRMED', '吴同学', 'student6@example.edu.cn', '2026-11-20 16:20:00.000', NULL),
  (5033, 1, 1012, 'CONFIRMED', '张同学', 'student1@example.edu.cn', '2026-11-21 19:00:00.000', NULL),
  (5034, 7, 1012, 'CONFIRMED', '赵同学', 'student3@example.edu.cn', '2026-11-23 11:30:00.000', NULL),
  (5035, 8, 1012, 'CONFIRMED', '孙同学', 'student4@example.edu.cn', '2026-11-25 18:15:00.000', NULL),
  (5036, 11, 1012, 'CONFIRMED', '郑同学', 'student7@example.edu.cn', '2026-11-27 20:40:00.000', NULL),
  (5037, 6, 1013, 'CONFIRMED', '陈同学', 'student2@example.edu.cn', '2026-11-22 10:10:00.000', NULL),
  (5038, 13, 1013, 'CONFIRMED', '林同学', 'student9@example.edu.cn', '2026-11-27 14:45:00.000', NULL),
  (5039, 9, 1014, 'CONFIRMED', '周同学', 'student5@example.edu.cn', '2026-11-25 09:00:00.000', NULL),
  (5040, 14, 1014, 'CONFIRMED', '杨同学', 'student10@example.edu.cn', '2026-11-28 12:00:00.000', NULL);

-- 常用验证查询（默认不执行修改）：
-- SELECT COUNT(*) FROM users;                         -- 15
-- SELECT COUNT(*) FROM activity_categories;           -- 15
-- SELECT COUNT(*) FROM activities;                    -- 16
-- SELECT COUNT(*) FROM activity_registrations;        -- 40
-- SELECT COUNT(*) FROM activities WHERE publish_status = 'published'; -- 14
-- SELECT COUNT(*) FROM activity_registrations WHERE registration_status = 'CONFIRMED'; -- 38

-- Initialize display nicknames for seeded users.
UPDATE users SET nickname=name WHERE nickname='';
