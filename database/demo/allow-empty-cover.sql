-- 仅供使用 database/init.sql 建立的独立 MySQL 演示库。此变更允许空封面，影响该库所有活动。
ALTER TABLE activities DROP CHECK chk_activities_published_complete,
  ADD CONSTRAINT chk_demo_published_complete
    CHECK (
      publish_status <> 'published'
      OR (
        CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 200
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
    );
