CREATE TABLE IF NOT EXISTS users (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, email VARCHAR(191) NOT NULL UNIQUE,
 name VARCHAR(50) NOT NULL DEFAULT '', nickname VARCHAR(50) NOT NULL DEFAULT '',
 student_no VARCHAR(50), avatar_url VARCHAR(500), user_type VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
 department VARCHAR(100), account_status TINYINT NOT NULL DEFAULT 1,
 deleted_at TIMESTAMP NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS user_roles(user_id BIGINT NOT NULL, role_name VARCHAR(40) NOT NULL, PRIMARY KEY(user_id,role_name));
INSERT INTO users(id,email,name,nickname,user_type,department)
 SELECT 1,'student1@example.edu.cn','张同学','校园漫游者','STUDENT','计算机科学与技术学院' WHERE NOT EXISTS(SELECT 1 FROM users WHERE id=1);
INSERT INTO users(id,email,name,nickname,user_type,department)
 SELECT 2,'teacher@example.edu.cn','李老师','校园同行者','TEACHER','软件工程学院' WHERE NOT EXISTS(SELECT 1 FROM users WHERE id=2);
INSERT INTO user_roles SELECT 1,'USER' WHERE NOT EXISTS(SELECT 1 FROM user_roles WHERE user_id=1 AND role_name='USER');
INSERT INTO user_roles SELECT 2,'USER' WHERE NOT EXISTS(SELECT 1 FROM user_roles WHERE user_id=2 AND role_name='USER');
CREATE TABLE IF NOT EXISTS activities (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, title VARCHAR(200), title_font VARCHAR(20) DEFAULT 'sans', cover_url VARCHAR(2048),
 start_time TIMESTAMP, publish_status VARCHAR(20), created_by BIGINT, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS activity_registrations (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, activity_id BIGINT, user_id BIGINT,
 registration_status VARCHAR(20), registered_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS activity_categories(id BIGINT PRIMARY KEY, name VARCHAR(64));
ALTER TABLE activities ADD COLUMN IF NOT EXISTS category_id BIGINT;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS campus VARCHAR(100) DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS location VARCHAR(500) DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS summary VARCHAR(10000) DEFAULT '';
ALTER TABLE activities ADD COLUMN IF NOT EXISTS end_time TIMESTAMP;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS registration_start TIMESTAMP;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS registration_end TIMESTAMP;
ALTER TABLE activities ADD COLUMN IF NOT EXISTS capacity INT;
