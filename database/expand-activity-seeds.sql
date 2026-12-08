-- 为已经初始化过的开发数据库补充活动，不会删除或覆盖现有记录。
-- 可重复执行；若 1017-1037 中某个主键已经存在，INSERT IGNORE 会跳过该行。
-- 依赖 database/init.sql 中已有的用户和活动分类。

SET NAMES utf8mb4;
SET time_zone = '+08:00';
USE campus_activity;

INSERT IGNORE INTO activities
  (id, title_font, title, cover_url, category_id, campus, department, location,
   organizer_name, summary, description, registration_start, registration_end,
   start_time, end_time, capacity, publish_status, view_count, created_by)
VALUES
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
