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
CREATE INDEX IF NOT EXISTS showcase_status ON activity_registrations(activity_id,registration_status);
