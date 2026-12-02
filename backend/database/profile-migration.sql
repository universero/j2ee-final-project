-- Existing MySQL users table: run ONCE. Does not drop tables or delete activity history.
ALTER TABLE users
 ADD COLUMN nickname VARCHAR(50) NOT NULL DEFAULT '',
 ADD COLUMN student_no VARCHAR(50) NULL,
 ADD COLUMN deleted_at DATETIME(3) NULL;
UPDATE users SET nickname=name WHERE nickname='';
