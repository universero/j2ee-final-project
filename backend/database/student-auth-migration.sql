-- Select the existing Actiful MySQL database after applying profile-migration.sql if needed.
-- This migration can be rerun and leaves users, roles and activity registrations intact.

CREATE TABLE IF NOT EXISTS student_credentials (
  user_id BIGINT UNSIGNED NOT NULL,
  student_no VARCHAR(50) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY uk_student_credentials_student_no (student_no),
  CONSTRAINT fk_student_credentials_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS email_login_codes (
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

-- Existing databases already have email_login_codes without a purpose column.
SET @actiful_add_code_purpose = IF(EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'email_login_codes' AND column_name = 'purpose'
), 'SELECT 1',
   'ALTER TABLE email_login_codes ADD COLUMN purpose VARCHAR(8) NOT NULL DEFAULT ''REGISTER'' COMMENT ''REGISTER 或 LOGIN'' AFTER email');
PREPARE actiful_code_purpose FROM @actiful_add_code_purpose;
EXECUTE actiful_code_purpose;
DEALLOCATE PREPARE actiful_code_purpose;
