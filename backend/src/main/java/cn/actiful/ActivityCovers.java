package cn.actiful;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Stable, category-aware cover selection for generated demo activities. */
final class ActivityCovers {
    private static final Map<String, String> BY_TITLE = Map.ofEntries(
        Map.entry("从零读懂大语言模型", "/images/campus-ai-lecture.jpg"),
        Map.entry("数据可视化入门讲座", "/images/campus-hackathon.jpg"),
        Map.entry("隐私保护与密码学基础", "/images/campus-algorithm-contest.jpg"),
        Map.entry("产品经理的一天", "/images/campus-career-meetup.jpg"),
        Map.entry("和游戏美术师聊作品集", "/images/campus-game-art-portfolio.jpg"),
        Map.entry("纪录片剪辑主创交流", "/images/campus-film-workshop.jpg"),
        Map.entry("校友谈新能源研发岗位", "/images/campus-renewable-energy-talk.jpg"),
        Map.entry("与独立动画团队聊分镜", "/images/campus-animation-storyboard.jpg"),
        Map.entry("校园广播剧制作幕后", "/images/campus-radio-drama-studio.jpg"),
        Map.entry("冬日蓝晒工作坊", "/images/campus-cyanotype-workshop.jpg"),
        Map.entry("手作装帧小课堂", "/images/campus-boardgame-club.jpg"),
        Map.entry("校园速写与水彩体验", "/images/campus-watercolor-workshop.jpg"),
        Map.entry("午间室内乐音乐会", "/images/campus-music-portrait.webp"),
        Map.entry("校园即兴喜剧专场", "/images/campus-stage-performance.jpg"),
        Map.entry("冬夜民谣小舞台", "/images/campus-music.webp"),
        Map.entry("无障碍导航原型赛", "/images/campus-hackathon.jpg"),
        Map.entry("校园节能数据挑战赛", "/images/campus-algorithm-contest.jpg"),
        Map.entry("传感器创意设计赛", "/images/campus-ai-lecture.jpg"),
        Map.entry("冬季算法接力赛", "/images/campus-algorithm-contest.jpg"),
        Map.entry("数据故事三分钟挑战赛", "/images/campus-hackathon.jpg"),
        Map.entry("校园服务小程序创意赛", "/images/campus-club-fair-portrait.webp"),
        Map.entry("校园羽毛球双打交流赛", "/images/campus-badminton-doubles.jpg"),
        Map.entry("冬季三人篮球赛", "/images/campus-basketball-game.jpg"),
        Map.entry("校园定向打卡赛", "/images/campus-running-club.jpg"),
        Map.entry("四人趣味接力赛", "/images/campus-running-club.jpg"),
        Map.entry("乒乓球友谊积分赛", "/images/campus-table-tennis.jpg"),
        Map.entry("冬日健步积分赛", "/images/campus-running-club.jpg"),
        Map.entry("校园故事海报设计赛", "/images/campus-watercolor-workshop.jpg"),
        Map.entry("镜头里的冬日摄影赛", "/images/campus-photography-walk.jpg"),
        Map.entry("三分钟原创朗读赛", "/images/campus-stage-performance.jpg"),
        Map.entry("旧书整理与共享书架维护", "/images/campus-library-volunteer.jpg"),
        Map.entry("校园无障碍路线巡查", "/images/campus-volunteers.webp"),
        Map.entry("冬季校园环保巡护", "/images/campus-community-fieldwork.jpg"),
        Map.entry("社区长者手机课堂志愿服务", "/images/campus-library-volunteer.jpg"),
        Map.entry("社区阅读陪伴志愿服务", "/images/campus-volunteers.webp"),
        Map.entry("公共空间垃圾分类引导", "/images/campus-community-fieldwork.jpg"),
        Map.entry("社区便民设施调研", "/images/campus-community-fieldwork.jpg"),
        Map.entry("非遗工坊走访与记录", "/images/campus-photography-walk.jpg"),
        Map.entry("城市公园鸟类观察", "/images/campus-volunteers-portrait.webp"),
        Map.entry("街区无障碍环境观察", "/images/campus-community-fieldwork.jpg"),
        Map.entry("社区雨水花园调查", "/images/campus-photography-walk.jpg"),
        Map.entry("共享单车点位观察", "/images/campus-volunteers-portrait.webp"),
        Map.entry("图书馆书目核验勤工岗", "/images/campus-library-job.jpg"),
        Map.entry("阅览区秩序协助勤工岗", "/images/campus-library-volunteer.jpg"),
        Map.entry("资料数字化录入勤工岗", "/images/campus-event-crew.jpg"),
        Map.entry("事务大厅咨询引导勤工岗", "/images/campus-library-job.jpg"),
        Map.entry("校园展厅值班勤工岗", "/images/campus-library-volunteer.jpg"),
        Map.entry("校园物资登记勤工岗", "/images/campus-event-crew.jpg"),
        Map.entry("校园展演签到协助", "/images/campus-event-crew.jpg"),
        Map.entry("冬季论坛会场引导", "/images/campus-club-fair.webp"),
        Map.entry("校园创意市集现场协调", "/images/campus-career-meetup.jpg"),
        Map.entry("校友交流会签到与引导", "/images/campus-event-crew.jpg"),
        Map.entry("社团成果展布展协助", "/images/campus-club-fair.webp"),
        Map.entry("校园艺术展撤展协助", "/images/campus-career-meetup.jpg"),
        Map.entry("桌游社开放体验", "/images/campus-boardgame-club.jpg"),
        Map.entry("校园合唱社开放排练", "/images/campus-music.webp"),
        Map.entry("手工社编织体验", "/images/campus-watercolor-workshop.jpg"),
        Map.entry("项目展示与答辩训练", "/images/campus-ai-lecture.jpg"),
        Map.entry("跨专业访谈方法入门", "/images/campus-career-meetup.jpg"),
        Map.entry("校园活动策划与风险管理", "/images/campus-event-crew.jpg")
    );

    private static final Map<Integer, List<String>> BY_CATEGORY = Map.ofEntries(
        Map.entry(101, List.of(
            "/images/campus-ai-lecture.jpg",
            "/images/campus-hackathon.jpg",
            "/images/campus-algorithm-contest.jpg",
            "/images/campus-club-fair.webp"
        )),
        Map.entry(102, List.of(
            "/images/campus-career-meetup.jpg",
            "/images/campus-game-art-portfolio.jpg",
            "/images/campus-renewable-energy-talk.jpg"
        )),
        Map.entry(103, List.of(
            "/images/campus-film-workshop.jpg",
            "/images/campus-animation-storyboard.jpg",
            "/images/campus-radio-drama-studio.jpg",
            "/images/campus-stage-performance.jpg"
        )),
        Map.entry(104, List.of(
            "/images/campus-watercolor-workshop.jpg",
            "/images/campus-cyanotype-workshop.jpg",
            "/images/campus-boardgame-club.jpg",
            "/images/campus-music.webp",
            "/images/campus-music-portrait.webp",
            "/images/campus-stage-performance.jpg",
            "/images/campus-photography-walk.jpg"
        )),
        Map.entry(201, List.of(
            "/images/campus-hackathon.jpg",
            "/images/campus-algorithm-contest.jpg",
            "/images/campus-ai-lecture.jpg",
            "/images/campus-club-fair-portrait.webp"
        )),
        Map.entry(202, List.of(
            "/images/campus-badminton-doubles.jpg",
            "/images/campus-basketball-game.jpg",
            "/images/campus-running-club.jpg",
            "/images/campus-table-tennis.jpg"
        )),
        Map.entry(203, List.of(
            "/images/campus-photography-walk.jpg",
            "/images/campus-stage-performance.jpg",
            "/images/campus-music.webp"
        )),
        Map.entry(301, List.of(
            "/images/campus-library-volunteer.jpg",
            "/images/campus-volunteers.webp",
            "/images/campus-community-fieldwork.jpg"
        )),
        Map.entry(302, List.of(
            "/images/campus-community-fieldwork.jpg",
            "/images/campus-photography-walk.jpg",
            "/images/campus-volunteers-portrait.webp"
        )),
        Map.entry(401, List.of(
            "/images/campus-library-job.jpg",
            "/images/campus-library-volunteer.jpg",
            "/images/campus-event-crew.jpg"
        )),
        Map.entry(402, List.of(
            "/images/campus-event-crew.jpg",
            "/images/campus-club-fair.webp",
            "/images/campus-career-meetup.jpg"
        ))
    );

    private static final Set<String> LEGACY_COVERS = Set.of(
        "",
        "/images/landing-party.png",
        "/images/campus-club-fair.webp",
        "/images/campus-club-fair-portrait.webp",
        "/images/campus-music.webp",
        "/images/campus-music-portrait.webp",
        "/images/campus-volunteers.webp",
        "/images/campus-volunteers-portrait.webp"
    );

    private ActivityCovers() {}

    static String choose(int category, String title, String campus) {
        String curated = BY_TITLE.get(title);
        if (curated != null) return curated;
        String matched = keywordCover(category, title);
        if (matched != null) return matched;
        var covers = coversFor(category);
        int index = Math.floorMod(Objects.hash(title, campus), covers.size());
        return covers.get(index);
    }

    /**
     * Showcase titles include all 150 templates and may gain a dated "加场" suffix.
     * Match the subject before falling back to a broad category pool so that, for
     * example, badminton never receives a basketball cover.
     */
    private static String keywordCover(int category, String title) {
        String text = Objects.toString(title, "")
            .toLowerCase(Locale.ROOT)
            .replace(" ", "");

        // Concrete sports also appear in temporary staffing titles.
        if (has(text, "羽毛球")) return "/images/campus-badminton-doubles.jpg";
        if (has(text, "乒乓球")) return "/images/campus-table-tennis.jpg";
        if (has(text, "篮球", "投篮")) return "/images/campus-basketball-game.jpg";
        if (has(text, "飞盘", "接力", "定向", "配速", "运动会", "校园跑"))
            return "/images/campus-running-club.jpg";

        // Subjects whose meaning is more specific than their database category.
        if (has(text, "蓝晒")) return "/images/campus-cyanotype-workshop.jpg";
        if (has(text, "游戏美术", "字体设计", "建筑师"))
            return "/images/campus-game-art-portfolio.jpg";
        if (has(text, "新能源")) return "/images/campus-renewable-energy-talk.jpg";
        if (has(text, "广播剧", "播客", "配音", "拟音", "音频"))
            return "/images/campus-radio-drama-studio.jpg";
        if (has(text, "动画", "分镜")) return "/images/campus-animation-storyboard.jpg";
        if (has(text, "纪录片", "微电影", "剪辑", "映后"))
            return "/images/campus-film-workshop.jpg";

        switch (category) {
            case 101 -> {
                if (has(text, "数据", "python", "excel", "图表"))
                    return "/images/campus-algorithm-contest.jpg";
                if (has(text, "简历", "面试", "实习", "项目展示", "人物访谈", "讲好一个故事"))
                    return "/images/campus-career-meetup.jpg";
                if (has(text, "树叶", "动物", "鸟鸣"))
                    return "/images/campus-photography-walk.jpg";
                return "/images/campus-ai-lecture.jpg";
            }
            case 102 -> {
                // Guest sessions are visually closest to a small career conversation.
                return "/images/campus-career-meetup.jpg";
            }
            case 103 -> {
                if (has(text, "话剧", "音乐剧", "喜剧"))
                    return "/images/campus-stage-performance.jpg";
                return "/images/campus-film-workshop.jpg";
            }
            case 104 -> {
                if (has(text, "弦乐", "民谣", "爵士", "音乐"))
                    return "/images/campus-music.webp";
                if (has(text, "桌游", "解谜", "纸上城市"))
                    return "/images/campus-boardgame-club.jpg";
                if (has(text, "摄影", "人像", "光影"))
                    return "/images/campus-photography-walk.jpg";
                if (has(text, "街舞", "摇摆舞", "学段舞"))
                    return "/images/campus-stage-performance.jpg";
                return "/images/campus-watercolor-workshop.jpg";
            }
            case 201 -> {
                if (has(text, "商业", "品牌", "创业", "路演"))
                    return "/images/campus-career-meetup.jpg";
                if (has(text, "演讲", "翻译"))
                    return "/images/campus-stage-performance.jpg";
                if (has(text, "ai", "小程序", "原型", "传感器", "小车", "纸桥"))
                    return "/images/campus-hackathon.jpg";
                return "/images/campus-algorithm-contest.jpg";
            }
            case 202 -> {
                // The remaining showcase sports are running or field activities.
                return "/images/campus-running-club.jpg";
            }
            case 203 -> {
                if (has(text, "歌手", "歌曲", "乐队"))
                    return "/images/campus-music.webp";
                if (has(text, "海报", "插画"))
                    return "/images/campus-watercolor-workshop.jpg";
                if (has(text, "摄影", "镜头"))
                    return "/images/campus-photography-walk.jpg";
                return "/images/campus-stage-performance.jpg";
            }
            case 301 -> {
                if (has(text, "有声书", "旧书", "读物", "阅读", "绘本"))
                    return "/images/campus-library-volunteer.jpg";
                if (has(text, "垃圾", "草坪", "电池", "无障碍"))
                    return "/images/campus-community-fieldwork.jpg";
                return "/images/campus-volunteers.webp";
            }
            case 302 -> {
                if (has(text, "口述史", "非遗", "招牌", "鸟类", "植物", "书店"))
                    return "/images/campus-photography-walk.jpg";
                return "/images/campus-community-fieldwork.jpg";
            }
            case 401 -> {
                if (has(text, "图书馆", "书目", "阅览", "书架"))
                    return "/images/campus-library-volunteer.jpg";
                if (has(text, "展厅", "录入", "扫描", "校对"))
                    return "/images/campus-event-crew.jpg";
                return "/images/campus-library-job.jpg";
            }
            case 402 -> {
                if (has(text, "音乐节")) return "/images/campus-stage-performance.jpg";
                if (has(text, "市集", "社团", "布展")) return "/images/campus-club-fair.webp";
                if (has(text, "校友", "论坛", "行业分享"))
                    return "/images/campus-career-meetup.jpg";
                return "/images/campus-event-crew.jpg";
            }
            default -> {
                return null;
            }
        }
    }

    private static boolean has(String text, String... terms) {
        for (String term : terms) {
            if (text.contains(term)) return true;
        }
        return false;
    }

    static String chooseVariant(int category, int index) {
        var covers = coversFor(category);
        return covers.get(Math.floorMod(index, covers.size()));
    }

    private static List<String> coversFor(int category) {
        return BY_CATEGORY.getOrDefault(category, List.of("/images/campus-club-fair.webp"));
    }

    static boolean shouldMigrate(String cover) {
        return cover == null || LEGACY_COVERS.contains(cover.trim());
    }
}
