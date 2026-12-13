package cn.actiful;

import static cn.actiful.Seed.*;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Full fixture. Only new sessions are added after initialization. */
final class DemoData {
    record Student(long id,String name,String email,String campus,int interest,List<Event> schedule) {
        boolean free(Event e) {
            return schedule.stream().noneMatch(a->a.start().isBefore(e.end()) && e.start().isBefore(a.end()));
        }
    }
    final Connection db;
    final LocalDateTime now;
    final Random rng=new Random(1949);
    final List<Student> students=new ArrayList<>();
    final List<Long> managers=new ArrayList<>();
    final Set<String> columns=new HashSet<>();
    final Map<String,Integer> hosts=new LinkedHashMap<>();
    final Map<String,Long> owners=new HashMap<>();
    final List<Event> templates;
    final Set<String> featured=new HashSet<>(), cancelled=new HashSet<>();
    int registrations;

    DemoData(Connection db,LocalDateTime now) throws Exception {
        this.db=db;
        this.now=now;
        templates=plan(now);
        check(templates,now,false);
        try(var s=db.createStatement(); var r=s.executeQuery("SELECT * FROM activities WHERE 1=0")) {
            for(int i=1;i<=r.getMetaData().getColumnCount();i++)
                columns.add(r.getMetaData().getColumnName(i).toLowerCase(Locale.ROOT));
        }
    }

    static void populate(Connection db,LocalDateTime now) throws Exception {
        boolean mysql=db.getMetaData().getDatabaseProductName().equals("MySQL");
        if(mysql) run(db,"SET time_zone='+08:00'");
        var data=new DemoData(db,now);
        if(!data.columns.contains("organizer_name"))
            throw new SQLException("完整演示需要 showcase.sql 或 database/init.sql 的完整表结构");
        run(db,"CREATE TABLE IF NOT EXISTS demo_runs (batch_key VARCHAR(64) PRIMARY KEY, ran_at TIMESTAMP NOT NULL)");
        String day=now.toLocalDate().toString();
        if(one(db,"SELECT 1 FROM demo_runs WHERE batch_key=?",day)!=null) return;
        boolean initial=one(db,"SELECT 1 FROM demo_runs WHERE batch_key='initial'")==null;
        if(initial) {
            if(!"student1@example.edu.cn".equals(one(db,"SELECT email FROM users WHERE id=1")) ||
                !Set.of("teacher@example.edu.cn","organizer@example.edu.cn").contains(
                    Objects.toString(one(db,"SELECT email FROM users WHERE id=2"),"")))
                throw new SQLException("请使用项目初始化的独立演示库");
            // Use the existing activity-only import, including its checks for manual registrations.
            write(db,data.templates,false,2,false);
        }
        db.setAutoCommit(false);
        try {
            run(db,"INSERT INTO demo_runs VALUES (?,?)",day,now);
            if(initial) run(db,"INSERT INTO demo_runs VALUES ('initial',?)",now);
            data.accounts(initial);
            if(initial) data.initialize();
            else data.replenish();
            db.commit();
            System.out.println("演示数据维护完成，本次新增报名记录 "+data.registrations);
        } catch(Exception e) {
            db.rollback();
            throw e;
        } finally { db.setAutoCommit(true); }
    }

    long account(int n,String name,String department,String type,String role,boolean initial) throws SQLException {
        String email="campus"+n+"@demo.invalid";
        if(initial) {
            run(db,"INSERT INTO users(email,name,nickname,student_no,user_type,department,created_at) VALUES(?,?,?,?,?,?,?)",
                email,name,n<500?name.substring(1):name,"10242"+String.format("%06d",n),type,department,now.minusDays(60+n%300));
        }
        String value=one(db,"SELECT id FROM users WHERE email=? AND deleted_at IS NULL AND account_status=1",email);
        if(value==null) return 0;
        long id=Long.parseLong(value);
        if(initial) {
            run(db,"INSERT INTO user_roles(user_id,role_name) VALUES(?,'USER')",id);
            if(role!=null) run(db,"INSERT INTO user_roles(user_id,role_name) VALUES(?,?)",id,role);
        }
        return id;
    }
    void accounts(boolean initial) throws SQLException {
        String[] departments="计算机科学与技术学院 软件工程学院 数据科学与工程学院 数学科学学院 经济与管理学院 心理与认知科学学院 教育学部 传播学院 外语学院 体育与健康学院 美术学院 中国语言文学系".split(" ");
        String surnames="林陈张刘沈苏许周王李赵孙钱吴陆黄杜顾杨唐";
        String[] names="知夏 明远 雨桐 星辰 亦宁 佳音 思源 云舒 可欣 晨阳 之恒 若溪 安然 子墨 予安 清扬 宇航 沐言 晓彤 嘉树 乐天 书涵 念初 文博 宛晴".split(" ");
        for(int i=1;i<500;i++) {
            String name=""+surnames.charAt(i%20)+names[i/20];
            long id=account(i,name,departments[i%12],"STUDENT",null,initial);
            if(id>0) students.add(new Student(id,name,"campus"+i+"@demo.invalid",CAMPUSES[i%10<5?0:i%10<9?1:2],
                new int[]{101,102,104,203,202,301,302,201,401,402}[(i/10)%10],new ArrayList<>()));
        }
        managers.add(2L);
        if(initial && one(db,"SELECT 1 FROM user_roles WHERE user_id=2 AND role_name='SCHOOL_ACTIVITY_ADMIN'")==null)
            run(db,"INSERT INTO user_roles(user_id,role_name) VALUES(2,'SCHOOL_ACTIVITY_ADMIN')");
        for(int i=1;i<30;i++) {
            String role=i<3?"SCHOOL_ACTIVITY_ADMIN":i<15?"COLLEGE_ACTIVITY_ADMIN":"CLUB_ACTIVITY_ADMIN";
            managers.add(account(500+i,surnames.charAt(i%20)+(i<15?"老师":"同学"),
                i<3?"学生工作部":departments[i%12],i<15?"TEACHER":"STUDENT",role,initial));
        }
        if(initial && one(db,"SELECT 1 FROM user_roles WHERE role_name='SYSTEM_ADMIN'")==null)
            account(530,"系统管理员","信息化办公室","TEACHER","SYSTEM_ADMIN",true);
        for(var e:templates) {
            var host=e.topic().host();
            int group=host.matches(".*(社|协会|队|团|台|学生会)$")?15:host.matches(".*(学院|系)$")?3:0;
            int index=hosts.computeIfAbsent(host,h->group+(int)hosts.values().stream()
                .filter(v->group==15?v>=15:group==3?v>=3&&v<15:v<3).count()%(group==15?15:group==3?12:3));
            owners.put(host,managers.get(index));
        }
    }
    long key(String title) throws SQLException {
        return Long.parseLong(one(db,"SELECT activity_id FROM demo_activity_keys WHERE seed_title=?",title));
    }
    void initialize() throws SQLException {
        // Curate one demo student's itinerary without filling every recommended session.
        List<Event> itinerary=new ArrayList<>();
        for(String state:List.of("报名中","已结束")) {
            int quota=state.equals("报名中")?4:5;
            for(var e:templates) {
                if(!state.equals(e.state()) || itinerary.stream().anyMatch(a->a.start().toLocalDate().equals(e.start().toLocalDate()))) continue;
                if(e.start().toLocalDate().equals(now.toLocalDate())) continue;
                itinerary.add(e);
                featured.add(e.topic().title());
                if(--quota==0) break;
            }
        }
        templates.stream().filter(e->e.state().equals("报名中")&&!featured.contains(e.topic().title()))
            .skip(8).limit(2).forEach(e->cancelled.add(e.topic().title()));
        for(var e:templates) {
            long id=key(e.topic().title());
            run(db,"UPDATE activities SET created_by=? WHERE id=?",owners.get(e.topic().host()),id);
            enroll(e,id);
        }
        String[] titles="大模型应用进阶工作坊 读书会领读人招募 摄影暗房开放日 校园乐队招新 机器人创客集训 排球新生杯 方言配音大赛 社区图书漂流 城市声音采集 书库上架助理 迎新引导员 简历互评会 校园直播访谈 广播剧试听会 春日素描课 数据可视化擂台 羽毛球单打赛 新生朗诵会 公益义卖 老街建筑测绘".split(" ");
        int[] categories={101,301,104,104,201,202,203,301,302,401,402,101,102,103,104,201,202,203,301,302};
        for(int i=0;i<titles.length;i++) {
            int category=categories[i];
            var e=templates.stream().filter(a->a.topic().category()==category).findFirst().orElseThrow();
            String status=i<12?"draft":i<17?"offline":"cancelled";
            run(db,"""
                INSERT INTO activities(title,cover_url,category_id,campus,location,organizer_name,summary,description,
                    registration_start,registration_end,start_time,end_time,capacity,publish_status,created_by)
                VALUES (?,'',?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,titles[i],e.topic().category(),e.campus(),e.topic().room(),e.topic().host(),titles[i],titles[i],
                now.toLocalDate().plusDays(1).atTime(8,0),now.toLocalDate().plusDays(7).atTime(18,0),
                now.toLocalDate().plusDays(8+i).atTime(14,0),now.toLocalDate().plusDays(8+i).atTime(15,0),30,status,
                i%4==0?2:owners.get(e.topic().host()));
        }
    }
    void enroll(Event e,long id) throws SQLException {
        if(e.opens().isAfter(now)) return;
        String title=e.topic().title();
        int target=e.state().equals("预留满员")?e.capacity():Math.clamp(
            Math.round(e.capacity()*new double[]{.13,.18,.39,.45,.53,.68,.75,.83,.91,.98}[rng.nextInt(10)]),1,e.capacity()-1);
        if(e.state().equals("已结束") || e.state().equals("已截止"))
            target=Math.max(target,e.capacity()*3/4);
        var candidates=new ArrayList<>(students);
        Collections.shuffle(candidates,rng);
        candidates.sort(Comparator.comparingInt((Student s)->(s.campus.equals(e.campus())?2:0)
            +(s.interest==e.topic().category()?2:0)-s.schedule.size()/5).reversed());
        int drops=Math.max(1,target/16);
        try(var ps=db.prepareStatement("""
            INSERT INTO activity_registrations(activity_id,user_id,registration_status,applicant_name,applicant_email,
                registered_at,cancelled_at) VALUES(?,?,?,?,?,?,?)
            """)) {
            if(featured.contains(title)||cancelled.contains(title)) {
                boolean cancel=cancelled.contains(title);
                add(ps,id,e,1,one(db,"SELECT name FROM users WHERE id=1"),"student1@example.edu.cn",cancel);
                if(!cancel) target--;
            }
            int confirmed=target+(featured.contains(title)?1:0);
            for(var s:candidates) {
                if(target==0 && drops==0) break;
                if(!s.free(e)) continue;
                add(ps,id,e,s.id,s.name,s.email,target==0);
                if(target>0) { s.schedule.add(e); target--; } else drops--;
            }
            if(target>0) throw new SQLException("报名候选不足 "+title);
            ps.executeBatch();
            run(db,"UPDATE activities SET view_count=? WHERE id=?",confirmed*(4+rng.nextInt(9))+10+rng.nextInt(50),id);
        }
    }
    void add(PreparedStatement ps,long id,Event e,long user,String name,String email,boolean cancel) throws SQLException {
        var last=now.isBefore(e.closes())?now:e.closes();
        long span=Duration.between(e.opens(),last).getSeconds();
        var at=e.opens().plusSeconds(rng.nextLong(Math.max(1,span-1)));
        ps.setLong(1,id);
        ps.setLong(2,user);
        ps.setString(3,cancel?"CANCELLED":"CONFIRMED");
        ps.setString(4,name);
        ps.setString(5,email);
        ps.setObject(6,at);
        ps.setObject(7,cancel?at.plusSeconds(1):null);
        ps.addBatch();
        registrations++;
    }
    void replenish() throws SQLException {
        var busy=new HashMap<Long,Student>();
        students.forEach(s->busy.put(s.id,s));
        try(var q=db.prepareStatement("""
            SELECT r.user_id,a.start_time,a.end_time FROM activity_registrations r JOIN activities a ON a.id=r.activity_id
            WHERE a.end_time>? AND r.registration_status='CONFIRMED'
            """)) {
            q.setObject(1,now);
            try(var rs=q.executeQuery()) {
                while(rs.next()) {
                    var s=busy.get(rs.getLong(1));
                    if(s!=null) s.schedule.add(new Event(null,null,null,null,null,rs.getObject(2,LocalDateTime.class),
                        rs.getObject(3,LocalDateTime.class),0,0,null));
                }
            }
        }
        for(int c=0;c<3;c++) {
            String campus=CAMPUSES[c];
            var open=new ArrayList<Event>();
            try(var q=db.prepareStatement("""
                SELECT a.category_id,a.start_time,a.end_time,a.summary,a.title FROM activities a
                JOIN demo_activity_keys k ON k.activity_id=a.id
                WHERE a.campus=? AND a.publish_status='published' AND a.registration_start<=? AND a.registration_end>?
                AND a.start_time>? AND a.capacity>(SELECT COUNT(*) FROM activity_registrations r
                    WHERE r.activity_id=a.id AND r.registration_status='CONFIRMED')
                """)) {
                q.setString(1,campus);
                for(int i=2;i<=4;i++) q.setObject(i,now);
                try(var rs=q.executeQuery()) {
                    while(rs.next()) open.add(new Event(new Topic(rs.getInt(1),"","","",rs.getString(5)),campus,
                        "报名中",null,null,rs.getObject(2,LocalDateTime.class),rs.getObject(3,LocalDateTime.class),0,0,rs.getString(4)));
                }
            }
            var options=templates.stream().filter(e->e.campus().equals(campus)&&e.state().equals("报名中")).toList();
            var additions=new LinkedHashSet<Event>();
            for(var e:options) {
                if(open.stream().noneMatch(a->a.topic().category()==e.topic().category()) &&
                    additions.stream().noneMatch(a->a.topic().category()==e.topic().category())) additions.add(e);
            }
            if(open.stream().noneMatch(a->a.start().toLocalDate().equals(now.toLocalDate().plusDays(1)) && a.start().getHour()>=18))
                additions.add(options.get(1));
            if(open.stream().noneMatch(a->a.start().getDayOfWeek().getValue()>=6 && !a.end().isAfter(a.start().plusHours(1))))
                additions.add(options.get(2));
            for(String term:"人工智能 运动 兼职收入 志愿服务时长 竞赛队友".split(" "))
                if(open.stream().noneMatch(a->a.content().contains(term)))
                    options.stream().filter(e->e.content().contains(term)).findFirst().ifPresent(additions::add);
            for(var e:options.reversed()) {
                if(open.size()+additions.size()>=options.size()) break;
                if(open.stream().noneMatch(a->a.topic().title().startsWith(e.topic().title()))) additions.add(e);
            }
            for(var e:additions) {
                var t=e.topic();
                long owner=owners.get(t.host());
                if(owner==0) continue;
                var topic=new Topic(t.category(),t.host(),t.room(),t.intro(),t.title()+" · "+now.toLocalDate()+" 加场");
                var start=e.start();
                var end=e.end();
                while(one(db,"SELECT 1 FROM activities WHERE campus=? AND location=? AND start_time<? AND end_time>? AND publish_status='published'",
                    campus,t.room(),end,start)!=null) {
                    start=start.plusDays(1);
                    end=end.plusDays(1);
                }
                var session=new Event(topic,campus,"报名中",e.opens(),start.minusMinutes(30),start,end,e.capacity(),e.views(),e.summary());
                save(db,columns,session,null,owner);
                enroll(session,key(topic.title()));
            }
        }
    }
}
