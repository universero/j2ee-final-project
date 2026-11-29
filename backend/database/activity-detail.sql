-- MySQL 8.0.16+ 新库方案。不是现有数据库迁移，不会自动执行。
-- 先在选定的开发数据库执行；若已有同名表，请由后端编写 ALTER 迁移。
-- created_by/user_id 关联实际用户表；用户表尚不存在，待对接后补外键。
SET time_zone = '+08:00';
CREATE TABLE activity_categories (
 id BIGINT PRIMARY KEY,
 name VARCHAR(64) NOT NULL,
 parent_id BIGINT NULL,
 FOREIGN KEY (parent_id) REFERENCES activity_categories(id)
);
INSERT INTO activity_categories VALUES (100, '交流体验', NULL);
INSERT INTO activity_categories VALUES (101, '讲座', 100);
INSERT INTO activity_categories VALUES (102, '嘉宾见面会', 100);
INSERT INTO activity_categories VALUES (103, '主创交流', 100);
INSERT INTO activity_categories VALUES (104, '文艺体验', 100);
INSERT INTO activity_categories VALUES (200, '竞赛', NULL);
INSERT INTO activity_categories VALUES (201, '学科竞赛', 200);
INSERT INTO activity_categories VALUES (202, '体育竞赛', 200);
INSERT INTO activity_categories VALUES (203, '文艺竞赛', 200);
INSERT INTO activity_categories VALUES (300, '实践服务', NULL);
INSERT INTO activity_categories VALUES (301, '志愿服务', 300);
INSERT INTO activity_categories VALUES (302, '社会实践', 300);
INSERT INTO activity_categories VALUES (400, '校内兼职', NULL);
INSERT INTO activity_categories VALUES (401, '勤工助学', 400);
INSERT INTO activity_categories VALUES (402, '临时活动协助', 400);

CREATE TABLE activities (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 title VARCHAR(200) NOT NULL,
 cover_url VARCHAR(2048) NOT NULL,
 category_id BIGINT NULL,
 campus VARCHAR(100) NOT NULL,
 department VARCHAR(200) NOT NULL DEFAULT '',
 location VARCHAR(500) NOT NULL,
 organizer_name VARCHAR(200) NOT NULL,
 created_by BIGINT NOT NULL,
 title_font VARCHAR(20) NOT NULL DEFAULT 'sans',
 summary VARCHAR(10000) NOT NULL DEFAULT '',
 description TEXT NOT NULL,
 registration_start DATETIME(3) NULL,
 registration_end DATETIME(3) NULL,
 start_time DATETIME(3) NULL,
 end_time DATETIME(3) NULL,
 capacity INT NULL,
 publish_status VARCHAR(20) NOT NULL DEFAULT 'draft',
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
 FOREIGN KEY (category_id) REFERENCES activity_categories(id),
 CHECK (capacity > 0),
 CHECK (publish_status <> 'published' OR registration_start < registration_end),
 CHECK (publish_status <> 'published' OR registration_end <= start_time),
 CHECK (publish_status <> 'published' OR start_time < end_time),
 CHECK (publish_status IN ('draft','published','offline','cancelled')),
 CHECK (publish_status <> 'published' OR (
   CHAR_LENGTH(TRIM(title)) > 0 AND CHAR_LENGTH(TRIM(cover_url)) > 0
   AND CHAR_LENGTH(TRIM(campus)) > 0 AND CHAR_LENGTH(TRIM(location)) > 0
   AND CHAR_LENGTH(TRIM(organizer_name)) > 0
   AND category_id IS NOT NULL AND capacity IS NOT NULL
   AND registration_start IS NOT NULL AND registration_end IS NOT NULL
   AND start_time IS NOT NULL AND end_time IS NOT NULL
 ))
);
CREATE TABLE activity_registrations (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 user_id BIGINT NOT NULL,
 activity_id BIGINT NOT NULL,
 status VARCHAR(20) NOT NULL,
 applicant_name VARCHAR(200) NOT NULL,
 applicant_email VARCHAR(254) NOT NULL,
 registered_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 cancelled_at DATETIME(3) NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
 UNIQUE KEY uq_user_activity (user_id, activity_id),
 KEY idx_activity_status (activity_id, status),
 FOREIGN KEY (activity_id) REFERENCES activities(id),
 CHECK (status IN ('CONFIRMED','CANCELLED')),
 CHECK ((status = 'CONFIRMED' AND cancelled_at IS NULL)
     OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL))
);
-- 每场活动 category_id 必须指向叶子类型，应用层校验。
-- 新活动创建时分类必填；没有现有活动数据，不能自动给已有活动推断分类。
-- participantCount/joined/canRegister/canCancel 等均由查询和规则计算，不存列。

-- 草稿允许空文本、NULL 分类/容量/时间；API 将未填写时间的空字符串转换为 NULL。
-- 发布须应用层完整校验（含叶子分类、文本长度、时间、图片 URL），事务中原子保存并发布。
