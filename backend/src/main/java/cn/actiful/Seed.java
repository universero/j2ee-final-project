package cn.actiful;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.stream.*;

class Seed {
    static final String[] CAMPUSES = {"普陀校区","闵行校区","临港校区"};
    static final Map<Integer,String> LABELS = new TreeMap<>();
    static {
        int[] ids = {101,102,103,104,201,202,203,301,302,401,402};
        String[] names = "讲座 嘉宾见面会 主创交流 文艺体验 学科竞赛 体育竞赛 文艺竞赛 志愿服务 社会实践 勤工助学 临时活动协助".split(" ");
        for (int i=0;i<ids.length;i++) LABELS.put(ids[i], names[i]);
    }
    record Topic(int category,String host,String room,String intro,String title) {}
    record Event(Topic topic,String campus,String state,LocalDateTime opens,LocalDateTime closes,
                 LocalDateTime start,LocalDateTime end,int capacity,int views,String summary) {
        boolean available(LocalDateTime now) {
            return !opens.isAfter(now) && closes.isAfter(now) && start.isAfter(now);
        }
        String content() { return topic.title+" "+summary+" "+LABELS.get(topic.category); }
    }
    static List<Event> plan(LocalDateTime now) throws Exception {
        var pools = new TreeMap<Integer,List<Topic>>();
        var titles = new HashSet<String>();
        for (String line:new String(Objects.requireNonNull(Seed.class.getResourceAsStream("/demo-topics.txt")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
            if (line.isBlank() || line.startsWith("#")) continue;
            var p=line.split("[|]");
            int id=Integer.parseInt(p[0]);
            for (String title:p[4].split("/")) {
                if (!LABELS.containsKey(id) || !titles.add(title)) throw new IllegalArgumentException(line);
                pools.computeIfAbsent(id,k->new ArrayList<>()).add(new Topic(id,p[1],p[2],p[3],title));
            }
        }
        if (titles.size()!=150) throw new IllegalArgumentException("选题数量应为 150");
        var random=new Random(20261213);
        // 每类先给三个校区各一场，再按剩余配额分配。临港优先安排不同兴趣。
        var groups=List.of(new ArrayList<Topic>(),new ArrayList<Topic>(),new ArrayList<Topic>());
        var extra=new ArrayList<Topic>();
        for (var pool:pools.values()) {
            for (var group:groups) group.add(pool.remove(0));
            extra.addAll(pool);
        }
        Collections.shuffle(extra,random);
        var result=new ArrayList<Event>();
        int[] totals={75,60,15}, open={45,36,9}, full={3,2,1}, future={12,10,2}, closed={8,6,1};
        for (int c=0;c<3;c++) {
            var group=groups.get(c);
            while(group.size()<totals[c]) group.add(extra.removeLast());
            int[] priority={101,104,301,201,202,401,302,102,402,103,203};
            var order=Arrays.stream(priority).boxed().toList();
            group.subList(0,11).sort(Comparator.comparingInt(t->order.indexOf(t.category)));
            // 近期活动按校区分别分配，周末保留短场。
            int[][] quotas={{3,4,6,12,12,8},{2,4,5,10,9,6},{1,1,1,2,3,1}};
            int[] lo={0,1,2,4,8,15}, hi={0,1,3,7,14,21};
            var days=new ArrayList<Integer>();
            for(int b=0;b<6;b++) for(int n=0;n<quotas[c][b];n++)
                days.add(lo[b]+n%(hi[b]-lo[b]+1));
            int weekend=IntStream.rangeClosed(2,8).filter(d->now.plusDays(d).getDayOfWeek().getValue()>=6).findFirst().orElseThrow();
            if(!days.contains(weekend)) days.set(weekend<=3?2:3,weekend);
            Collections.swap(days,1,days.indexOf(1));
            Collections.swap(days,2,days.indexOf(weekend));
            int boundary=open[c]+full[c];
            for(int i=0;i<group.size();i++) {
                var t=group.get(i);
                String state=i<open[c]?"报名中":i<boundary?"预留满员":i<boundary+future[c]?"尚未开放":
                    i<boundary+future[c]+closed[c]?"已截止":"已结束";
                int day=switch(state) {
                    case "报名中" -> days.get(i);
                    case "预留满员" -> 2+i%8;
                    case "尚未开放" -> 10+random.nextInt(21);
                    case "已截止" -> 1+i%5;
                    default -> -1-random.nextInt(30);
                };
                int minutes=switch(t.category) {
                    case 202,302,401,402 -> 90+30*random.nextInt(4);
                    case 201,203 -> 120;
                    default -> new int[]{30,45,60,90}[random.nextInt(4)];
                };
                if(i<3) minutes=60;
                int hour=i==1?18:i==2?10:minutes>90?new int[]{9,14,17}[i%3]:
                    new int[]{9,12,14,18,19}[i%5];
                var start=now.toLocalDate().plusDays(day).atTime(hour,0);
                if(day==0) {
                    while(start.isBefore(now.plusMinutes(90)) && start.getHour()<19) start=start.plusHours(1);
                    if(start.isBefore(now.plusMinutes(90)) || start.getHour()*60+minutes>1260)
                        start=now.toLocalDate().plusDays(1).atTime(hour,0);
                }
                // 同一场地不重叠，预留半小时换场。
                while(conflict(result,CAMPUSES[c],t.room,start,minutes))
                    start=start.plusDays(day<0?-1:1);
                var opens=now.toLocalDate().minusDays(1+random.nextInt(10)).atTime(8,0);
                var closes=start.minusMinutes(day<=1?30:60+random.nextInt(24)*60);
                if(state.equals("尚未开放")) opens=now.toLocalDate().plusDays(1+i%7).atTime(9,0);
                if(state.equals("已截止")) closes=now.toLocalDate().minusDays(1+i%3).atTime(18,0);
                if(state.equals("已截止") || state.equals("已结束")) opens=closes.minusDays(7+i%7);
                int capacity=switch(t.category) {
                    case 401,402 -> 4+random.nextInt(9);
                    case 101,102,103 -> 60+20*random.nextInt(6);
                    default -> 16+4*random.nextInt(10);
                };
                String summary=t.intro+(i<3?"一个人也能参加。":i%4==0?"欢迎和朋友一起参加。":"");
                result.add(new Event(t,CAMPUSES[c],state,opens,closes,start,start.plusMinutes(minutes),
                    capacity,10+random.nextInt(capacity*6),summary));
            }
        }
        return result;
    }
    static boolean conflict(List<Event> events,String campus,String room,LocalDateTime at,int duration) {
        return events.stream().anyMatch(e->e.campus.equals(campus) && e.topic.room.equals(room)
            && at.isBefore(e.end.plusMinutes(30)) && at.plusMinutes(duration+30).isAfter(e.start));
    }
    static void check(List<Event> rows,LocalDateTime now,boolean print) {
        for(var e:rows) {
            String actual=now.isBefore(e.opens)?"尚未开放":e.available(now)?"报名中":
                e.end.isBefore(now)?"已结束":"已截止";
            if(!e.opens.isBefore(e.closes)||!e.closes.isBefore(e.start)||!e.start.isBefore(e.end)
                ||!actual.equals(e.state.equals("预留满员")?"报名中":e.state))
                throw new IllegalStateException(e.toString());
        }
        for(String campus:CAMPUSES) {
            var all=rows.stream().filter(e->e.campus.equals(campus)).toList();
            var hits=all.stream().filter(e->e.state.equals("报名中")).toList();
            if(all.stream().map(e->e.topic.category).distinct().count()!=11 ||
               hits.stream().noneMatch(e->e.start.toLocalDate().equals(now.toLocalDate().plusDays(1)) &&
                   e.start.getHour()>=18 && e.content().contains("一个人")) ||
               hits.stream().noneMatch(e->e.start.getDayOfWeek().getValue()>=6 && !e.end.isAfter(e.start.plusHours(1))))
                throw new IllegalStateException(campus+" 排期覆盖不足");
            if(print) System.out.println(campus+" "+all.size()+" "+all.stream().collect(Collectors.groupingBy(Event::state,Collectors.counting())));
            for(String word:"人工智能 新手 竞赛队友 运动 志愿服务时长 兼职收入 职业方向 动手 实践证明".split(" ")) {
                long count=hits.stream().filter(e->e.content().contains(word)).count();
                if(count==0) throw new IllegalStateException(campus+" 缺少 "+word);
                if(print) System.out.print(word+"="+count+" ");
            }
            if(print) System.out.println();
        }
    }
    static int run(Connection db,String sql,Object... params) throws SQLException {
        try(var s=db.prepareStatement(sql)) {
            for(int i=0;i<params.length;i++) s.setObject(i+1,params[i]);
            return s.executeUpdate();
        }
    }
    static String one(Connection db,String sql,Object... params) throws SQLException {
        try(var s=db.prepareStatement(sql)) {
            for(int i=0;i<params.length;i++) s.setObject(i+1,params[i]);
            try(var rs=s.executeQuery()) { return rs.next()?rs.getString(1):null; }
        }
    }
    static void write(Connection db,List<Event> rows,boolean clean,long owner) throws SQLException {
        write(db,rows,clean,owner,true);
    }
    static void write(Connection db,List<Event> rows,boolean clean,long owner,boolean commit) throws SQLException {
        boolean mysql=db.getMetaData().getDatabaseProductName().equals("MySQL");
        if(mysql) {
            run(db,"SET time_zone='+08:00'");
            if(!clean && one(db,"SELECT 1 FROM information_schema.check_constraints WHERE constraint_schema=DATABASE() AND constraint_name='chk_activities_published_complete' AND LOWER(check_clause) LIKE '%cover_url%'")!=null)
                throw new SQLException("演示库禁止空封面，请先阅读 README.md 的 MySQL 说明");
        }
        var columns=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        try(var s=db.createStatement(); var rs=s.executeQuery("SELECT * FROM activities WHERE 1=0")) {
            var meta=rs.getMetaData();
            for(int i=1;i<=meta.getColumnCount();i++) columns.add(meta.getColumnName(i));
        }
        if(!clean && one(db,"SELECT id FROM users WHERE id=? AND account_status=1 AND deleted_at IS NULL",owner)==null)
            throw new SQLException("请指定现有可用的举办方账号 ID");
        // MySQL DDL 会隐式提交，因此先单独建映射表。只跟踪脚本实际插入的主键。
        run(db,"CREATE TABLE IF NOT EXISTS demo_activity_keys (seed_title VARCHAR(200) PRIMARY KEY, activity_id BIGINT "+
            (mysql?"UNSIGNED ":"")+"NOT NULL UNIQUE, FOREIGN KEY(activity_id) REFERENCES activities(id) ON DELETE CASCADE)");
        db.setAutoCommit(false);
        try {
            var ids=new HashMap<String,Long>();
            try(var s=db.createStatement(); var rs=s.executeQuery("SELECT seed_title,activity_id FROM demo_activity_keys FOR UPDATE")) {
                while(rs.next()) ids.put(rs.getString(1),rs.getLong(2));
            }
            for(var entry:ids.entrySet()) {
                long id=entry.getValue();
                String title=one(db,"SELECT title FROM activities WHERE id=? FOR UPDATE",id);
                if(!entry.getKey().equals(title) || one(db,"SELECT 1 FROM activity_registrations WHERE activity_id=?",id)!=null)
                    throw new SQLException("活动已改名或存在报名记录，停止操作："+entry.getKey());
            }
            if(clean) {
                for(long id:ids.values()) run(db,"DELETE FROM activities WHERE id=?",id);
            } else {
                for(var label:LABELS.entrySet()) {
                    String name=one(db,"SELECT name FROM activity_categories WHERE id=?",label.getKey());
                    if(name==null && !mysql) run(db,"INSERT INTO activity_categories(id,name) VALUES (?,?)",label.getKey(),label.getValue());
                    else if(!label.getValue().equals(name)) throw new SQLException("分类不匹配 "+label);
                }
                for(var e:rows) save(db,columns,e,ids.remove(e.topic.title),owner);
                if(!ids.isEmpty()) throw new SQLException("选题已删除或改名，请先检查旧数据 "+ids.keySet());
            }
            if(!commit) return;
            db.commit();
            System.out.println(clean?"已清理 "+ids.size()+" 场":"已写入或刷新 "+rows.size()+" 场");
        } catch(Exception ex) {
            db.rollback();
            throw ex;
        }
    }
    static void save(Connection db,Set<String> columns,Event e,Long id,long owner) throws SQLException {
        var t=e.topic;
        var values=new LinkedHashMap<String,Object>();
        values.put("registration_start",e.opens);
        values.put("registration_end",e.closes);
        values.put("start_time",e.start);
        values.put("end_time",e.end);
        var now=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
        values.put("updated_at",now);
        if(columns.contains("created_at")) values.put("created_at",e.opens.isAfter(now)?now.minusHours(1):e.opens.minusDays(1));
        if(id!=null) {
            var assignments=values.keySet().stream().map(k->k+"=?").collect(Collectors.joining(","));
            var args=new ArrayList<>(values.values());
            args.add(id);
            run(db,"UPDATE activities SET "+assignments+" WHERE id=?",args.toArray());
            String existingCover=one(db,"SELECT cover_url FROM activities WHERE id=?",id);
            if(ActivityCovers.shouldMigrate(existingCover))
                run(db,"UPDATE activities SET cover_url=? WHERE id=?",
                    ActivityCovers.choose(t.category,t.title,e.campus),id);
            return;
        }
        if(one(db,"SELECT 1 FROM activities WHERE title=? AND campus=?",t.title,e.campus)!=null)
            throw new SQLException("已有同校区同名活动，未覆盖："+t.title);
        values.put("title",t.title);
        values.put("cover_url",ActivityCovers.choose(t.category,t.title,e.campus));
        values.put("category_id",t.category);
        values.put("campus",e.campus);
        values.put("location",t.room);
        values.put("summary",e.summary);
        values.put("capacity",e.capacity);
        values.put("publish_status","published");
        values.put("created_by",owner);
        if(columns.contains("department")) values.put("department",t.host);
        if(columns.contains("organizer_name")) values.put("organizer_name",t.host);
        if(columns.contains("view_count")) values.put("view_count",e.views);
        if(columns.contains("description")) values.put("description",e.summary+"请提前 10 分钟到达"+t.room+"签到。");
        String sql="INSERT INTO activities ("+String.join(",",values.keySet())+") VALUES ("+
            String.join(",",Collections.nCopies(values.size(),"?"))+")";
        try(var s=db.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            int i=1;
            for(var value:values.values()) s.setObject(i++,value);
            s.executeUpdate();
            try(var keys=s.getGeneratedKeys()) {
                if(!keys.next()) throw new SQLException("未返回活动主键");
                run(db,"INSERT INTO demo_activity_keys(seed_title,activity_id) VALUES (?,?)",t.title,keys.getLong(1));
            }
        }
    }
    public static void main(String[] args) throws Exception {
        String mode=args.length==0?"preview":args[0];
        var now=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
        if(mode.equals("test")) {
            for(int d=0;d<7;d++) for(int h=0;h<24;h++) {
                var time=now.plusDays(d).withHour(h).withMinute(59);
                check(plan(time),time,false);
            }
            System.out.println("168 个排期时点通过");
            return;
        }
        if(!Set.of("preview","apply","clean","full").contains(mode)) throw new IllegalArgumentException(mode);
        boolean clean=mode.equals("clean");
        var rows=clean?List.<Event>of():plan(now);
        if(!clean) check(rows,now,true);
        if(mode.equals("preview")) {
            for(var e:rows) System.out.printf("%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%d\t%s%n",
                e.campus,e.state,LABELS.get(e.topic.category),e.topic.title,e.opens,e.closes,e.start,e.end,e.capacity,e.summary);
            return;
        }
        if(mode.equals("apply") && args.length!=2) throw new IllegalArgumentException("apply 需要举办方用户 ID");
        String url=Objects.requireNonNull(System.getenv("DEMO_URL"),"需指定 DEMO_URL");
        try(var db=DriverManager.getConnection(url,System.getenv().getOrDefault("DEMO_USER","sa"),
                System.getenv().getOrDefault("DEMO_PASSWORD",""))) {
            if(mode.equals("full")) { DemoData.populate(db,now); return; }
            write(db,rows,clean,clean?0:Long.parseLong(args[1]));
        }
    }
}
