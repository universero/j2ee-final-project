package cn.actiful;

import static cn.actiful.ProfileController.ok;
import static org.springframework.http.HttpStatus.*;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("dev & showcase")
@RequestMapping("/api")
class ShowcaseActivities {
    private final JdbcTemplate db;
    private final ProfileController profiles;
    private static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private static final String SELECT="""
        SELECT a.*, (SELECT COUNT(*) FROM activity_registrations r
          WHERE r.activity_id=a.id AND r.registration_status='CONFIRMED') AS participants FROM activities a
        """;
    ShowcaseActivities(JdbcTemplate db,ProfileController profiles) {
        this.db=db;
        this.profiles=profiles;
    }
    static String time(ResultSet r,String key) throws SQLException {
        var dt=r.getObject(key,LocalDateTime.class);
        return dt==null?"":dt.atZone(ZONE).toOffsetDateTime().toString();
    }
    static String group(int category) {
        return switch(category) {
            case 101,102 -> "LECTURE";
            case 103 -> "CLUB";
            case 104,203 -> "ART";
            case 201 -> "COMPETITION";
            case 202 -> "SPORTS";
            case 301,302 -> "VOLUNTEER";
            default -> "OTHER";
        };
    }
    static Map<String,Object> row(ResultSet r,int n) throws SQLException {
        Map<String,Object> m=new LinkedHashMap<>();
        for(String field:"id title titleFont coverUrl categoryId campus location organizerName department summary description capacity publishStatus createdBy".split(" "))
            m.put(field,r.getObject(field.replaceAll("([A-Z])","_$1").toLowerCase(Locale.ROOT)));
        for(String field:"startTime endTime registrationStart registrationEnd createdAt updatedAt".split(" "))
            m.put(field,time(r,field.replaceAll("([A-Z])","_$1").toLowerCase(Locale.ROOT)));
        m.put("category",group(r.getInt("category_id")));
        m.put("participantCount",r.getInt("participants"));
        m.put("coverImageUrl",m.get("coverUrl"));
        return m;
    }
    List<Map<String,Object>> search(Map<String,String> params) {
        String order=switch(params.getOrDefault("sort","")) {
            case "HOT_DESC" -> "participants DESC,start_time";
            case "CREATED_AT_DESC" -> "created_at DESC";
            default -> "start_time";
        };
        StringBuilder sql=new StringBuilder(SELECT+" WHERE publish_status='published'");
        List<Object> args=new ArrayList<>();
        if(!params.getOrDefault("campus","").isBlank()) {
            sql.append(" AND campus=?");
            args.add(params.get("campus"));
        }
        for(String k:List.of("startDate","endDate")) {
            if(params.getOrDefault(k,"").isBlank()) continue;
            boolean start=k.equals("startDate");
            sql.append(start?" AND start_time>=?":" AND start_time<?");
            args.add(LocalDate.parse(params.get(k)).plusDays(start?0:1).atStartOfDay());
        }
        if(params.containsKey("hotOnly")) {
            sql.append(" AND start_time>?");
            args.add(LocalDateTime.now(ZONE));
        }
        String keyword=params.getOrDefault("keyword","").toLowerCase(Locale.ROOT);
        return db.query(sql+" ORDER BY "+order+",id",ShowcaseActivities::row,args.toArray()).stream()
            .filter(m->!params.containsKey("category")||params.get("category").equals(m.get("category")))
            .filter(m->(m.get("title")+" "+m.get("summary")+" "+m.get("location")).toLowerCase(Locale.ROOT).contains(keyword))
            .toList();
    }
    @GetMapping("/activities")
    Object list(@RequestParam Map<String,String> params,@RequestParam(defaultValue="1") int page,
                @RequestParam(defaultValue="12") int pageSize) {
        if(page<1||pageSize<1||pageSize>200) throw new ResponseStatusException(BAD_REQUEST);
        var all=search(params);
        return ok(Map.of("items",all.stream().skip((long)(page-1)*pageSize).limit(pageSize).toList(),
            "total",all.size(),"page",page,"pageSize",pageSize,"totalPages",(all.size()+pageSize-1)/pageSize));
    }
    @GetMapping("/activities/hot")
    Object hot(@RequestParam(defaultValue="") String campus,@RequestParam(defaultValue="6") int limit) {
        return ok(search(Map.of("campus",campus,"sort","HOT_DESC","hotOnly","true")).stream()
            .limit(Math.clamp(limit,1,20)).toList());
    }
    Map<String,Object> detail(long id,long user) {
        var m=db.query(SELECT+" WHERE id=? AND (publish_status='published' OR created_by=?)",
            ShowcaseActivities::row,id,user).stream().findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND));
        var registration=db.query("SELECT * FROM activity_registrations WHERE activity_id=? AND user_id=?",(r,n)->{
            var reg=new HashMap<String,Object>();
            reg.put("id",r.getLong("id"));
            reg.put("activityId",id);
            reg.put("status",r.getString("registration_status"));
            reg.put("registeredAt",time(r,"registered_at"));
            reg.put("cancelledAt",r.getObject("cancelled_at")==null?null:time(r,"cancelled_at"));
            return reg;
        },id,user).stream().findFirst().orElse(null);
        boolean joined=registration!=null && "CONFIRMED".equals(registration.get("status"));
        var now=OffsetDateTime.now(ZONE);
        String blocked=user==0?"LOGIN_REQUIRED":!"published".equals(m.get("publishStatus"))?"NOT_PUBLISHED":
            m.get("createdBy").equals(user)?"ACTIVITY_CREATOR":
            now.isBefore(OffsetDateTime.parse((String)m.get("registrationStart")))?"REGISTRATION_NOT_STARTED":
            !now.isBefore(OffsetDateTime.parse((String)m.get("registrationEnd")))?"REGISTRATION_CLOSED":null;
        String reason=blocked!=null?blocked:joined?"ALREADY_REGISTERED":
            (int)m.get("participantCount")>=(int)m.get("capacity")?"CAPACITY_FULL":null;
        m.put("canRegister",reason==null);
        m.put("cannotRegisterReason",reason);
        m.put("canCancel",joined && blocked==null);
        m.put("cannotCancelReason",joined?blocked:"NOT_REGISTERED");
        m.put("serverTime",now);
        m.put("joined",joined);
        m.put("myRegistration",registration);
        m.put("category",m.get("categoryId")==null?"":Seed.LABELS.get(((Number)m.get("categoryId")).intValue()));
        m.put("organizer",Map.of("name",Objects.toString(m.get("organizerName"),"")));
        return m;
    }
    @GetMapping("/activities/{id}")
    Object get(@PathVariable long id,HttpServletRequest req) {
        var session=req.getSession(false);
        return ok(detail(id,session!=null && session.getAttribute("userId")!=null?profiles.user(req):0));
    }
    @PostMapping("/activities/{id}/registrations") @Transactional
    Object join(@PathVariable long id,HttpServletRequest req) { return change(id,profiles.user(req),false); }
    @DeleteMapping("/activities/{id}/registrations/me") @Transactional
    Object cancel(@PathVariable long id,HttpServletRequest req) { return change(id,profiles.user(req),true); }
    Object change(long id,long user,boolean cancel) {
        db.queryForList("SELECT id FROM activities WHERE id=? FOR UPDATE",id);
        var item=detail(id,user);
        if(!Boolean.TRUE.equals(item.get(cancel?"canCancel":"canRegister")))
            throw new ResponseStatusException(CONFLICT,"当前不可操作，请刷新活动状态");
        var now=LocalDateTime.now(ZONE);
        if(cancel) db.update("UPDATE activity_registrations SET registration_status='CANCELLED',cancelled_at=? WHERE activity_id=? AND user_id=?",now,id,user);
        else {
            var profile=profiles.profile(user);
            db.update("""
                MERGE INTO activity_registrations(activity_id,user_id,registration_status,applicant_name,applicant_email,registered_at,cancelled_at)
                KEY(activity_id,user_id) VALUES(?,?,'CONFIRMED',?,?,?,NULL)
                """,id,user,profile.get("name"),profile.get("email"),now);
        }
        return ok(detail(id,user));
    }
    @GetMapping("/me/activities/{id}")
    Object owned(@PathVariable long id,HttpServletRequest req) {
        long user=profiles.user(req);
        var item=detail(id,user);
        if(!item.get("createdBy").equals(user)) throw new ResponseStatusException(FORBIDDEN);
        return ok(item);
    }
    record Form(String title,String titleFont,String coverUrl,Integer categoryId,String campus,String location,
                String organizerName,String summary,String description,String registrationStart,String registrationEnd,
                String startTime,String endTime,Integer capacity,String publishStatus) {}
    static LocalDateTime parse(String value) {
        if(value==null||value.isBlank()) return null;
        try { return OffsetDateTime.parse(value).atZoneSameInstant(ZONE).toLocalDateTime(); }
        catch(DateTimeException e) { throw new ResponseStatusException(BAD_REQUEST,"时间格式错误"); }
    }
    @PostMapping("/me/activities") @Transactional
    Object create(@RequestBody Form form,HttpServletRequest req) { return save(form,null,profiles.user(req)); }
    @PutMapping("/me/activities/{id}") @Transactional
    Object edit(@RequestBody Form form,@PathVariable long id,HttpServletRequest req) { return save(form,id,profiles.user(req)); }
    Object save(Form f,Long id,long user) {
        var opens=parse(f.registrationStart);
        var closes=parse(f.registrationEnd);
        var start=parse(f.startTime);
        var end=parse(f.endTime);
        boolean publish="published".equals(f.publishStatus);
        if(!publish && !"draft".equals(f.publishStatus) ||
            f.capacity!=null && (f.capacity<1 || f.capacity>100000) ||
            publish && (f.title==null || f.title.isBlank() || f.categoryId==null || !Seed.LABELS.containsKey(f.categoryId)
              || f.capacity==null || opens==null || closes==null || start==null || end==null ||
              !opens.isBefore(closes) || closes.isAfter(start) || !start.isBefore(end)
              || f.location==null || f.location.isBlank() || f.campus==null || f.campus.isBlank()
              || f.organizerName==null || f.organizerName.isBlank()))
            throw new ResponseStatusException(BAD_REQUEST,"请检查活动信息");
        if(id==null) {
            var key=new GeneratedKeyHolder();
            db.update(c->{
                var ps=c.prepareStatement("INSERT INTO activities(created_by,publish_status) VALUES(?,'draft')",new String[]{"id"});
                ps.setLong(1,user);
                return ps;
            },key);
            id=key.getKey().longValue();
        }
        int count=db.update("""
            UPDATE activities SET title=?,title_font=?,cover_url=?,category_id=?,campus=?,location=?,organizer_name=?,
              summary=?,description=?,registration_start=?,registration_end=?,start_time=?,end_time=?,capacity=?,
              publish_status=?,updated_at=? WHERE id=? AND created_by=? AND publish_status='draft'
            """,f.title,f.titleFont,f.coverUrl,f.categoryId,f.campus,f.location,f.organizerName,f.summary,f.description,
            opens,closes,start,end,f.capacity,f.publishStatus,LocalDateTime.now(ZONE),id,user);
        if(count!=1) throw new ResponseStatusException(CONFLICT,"只能编辑自己的草稿");
        return ok(detail(id,user));
    }
}
