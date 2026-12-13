package cn.actiful;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.web.csrf.CsrfToken;

@RestController
@RequestMapping("/api")
public class ProfileController {
 private final JdbcTemplate db;
 private final java.nio.file.Path avatars;
 public ProfileController(JdbcTemplate db,@org.springframework.beans.factory.annotation.Value("${actiful.avatar-directory:data/avatars}") String avatars) {this.db=db;this.avatars=java.nio.file.Path.of(avatars);}
 static Map<String,Object> ok(Object value) {var m=new HashMap<String,Object>();m.put("code","OK");m.put("data",value);return m;}
 Long optionalUser(HttpServletRequest request) {
  var session=request.getSession(false);
  if(session==null || !(session.getAttribute("userId") instanceof Long id)) return null;
  var active=db.queryForList("SELECT id FROM users WHERE id=? AND account_status=1 AND deleted_at IS NULL",id);
  if(active.isEmpty()) {session.invalidate();return null;}
  return id;
 }
 long user(HttpServletRequest request) {
  Long id=optionalUser(request);
  if(id==null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"请先登录");
  return id;
 }
 Map<String,Object> profile(long id) {
  return db.queryForObject("SELECT * FROM users WHERE id=?", (rs,n)-> {
   var result=new LinkedHashMap<String,Object>();
   result.put("id",id);result.put("nickname",rs.getString("nickname"));result.put("name",rs.getString("name"));
   result.put("studentNo",Objects.toString(rs.getString("student_no"),""));result.put("userType",rs.getString("user_type"));
   result.put("department",Objects.toString(rs.getString("department"),""));result.put("email",rs.getString("email"));
   result.put("avatarUrl",Objects.toString(rs.getString("avatar_url"),""));
   result.put("roles",db.queryForList("SELECT role_name FROM user_roles WHERE user_id=?",String.class,id));return result;
  },id);
 }
 @GetMapping("/auth/csrf") Map<String,Object> csrf(CsrfToken token) {return ok(Map.of("token",token.getToken()));}
 @GetMapping("/me") Map<String,Object> me(HttpServletRequest r) {return ok(profile(user(r)));}
 public record Edit(@NotBlank @Size(max=50) String nickname,@NotBlank @Size(max=50) String name,
  @NotNull @Pattern(regexp="[A-Za-z0-9-]{0,50}") String studentNo,
  @NotNull @Pattern(regexp="STUDENT|TEACHER") String userType,
  @NotBlank @Size(max=100) String department) {}
 @PatchMapping("/me") @Transactional
 Map<String,Object> edit(HttpServletRequest r,@Valid @RequestBody Edit e) {
  long id=user(r);
  if(e.userType().equals("STUDENT") && e.studentNo().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"请填写学号");
  // Conditional writes also protect against a concurrently closed account.
  int count=db.update("UPDATE users SET nickname=?,name=?,student_no=?,user_type=?,department=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND account_status=1 AND deleted_at IS NULL",
   e.nickname().trim(),e.name().trim(),e.studentNo().isBlank()?null:e.studentNo(),e.userType(),e.department().trim(),id);
  if(count!=1) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"账号不可用");
  return ok(profile(id));
 }
<<<<<<< Updated upstream
=======
 @GetMapping("/me/activities") Map<String,Object> activities(HttpServletRequest r) {
  long id=user(r);
  String columns="a.id,a.title,a.title_font,a.cover_url,a.start_time,a.campus,a.location,a.publish_status";
  org.springframework.jdbc.core.RowMapper<Map<String,Object>> mapper=(rs,n)-> {
   var item=new LinkedHashMap<String,Object>();item.put("id",rs.getString("id"));item.put("title",Objects.toString(rs.getString("title"),"未命名活动"));
   item.put("titleFont",rs.getString("title_font"));item.put("coverUrl",rs.getString("cover_url"));
   var time=rs.getTimestamp("start_time");item.put("startTime",time==null?"":time.toInstant().toString());
   item.put("campus",rs.getString("campus"));
   item.put("location",rs.getString("location"));
   item.put("publishStatus",rs.getString("publish_status"));return item;
  };
  var created=db.query("SELECT "+columns+" FROM activities a WHERE a.created_by=? ORDER BY a.updated_at DESC",mapper,id);
  var joined=db.query("SELECT "+columns+" FROM activities a JOIN activity_registrations r ON a.id=r.activity_id WHERE r.user_id=? AND r.registration_status='CONFIRMED' AND a.publish_status='published' ORDER BY r.registered_at DESC",mapper,id);
  return ok(Map.of("created",created,"joined",joined));
 }
>>>>>>> Stashed changes
 @PostMapping("/auth/logout") Map<String,Object> logout(HttpServletRequest r,HttpServletResponse response) {
  var session=r.getSession(false);if(session!=null)session.invalidate();
  clearCookie(response);return ok(null);
 }
 public record Closure(@NotNull @Pattern(regexp="注销账号") String confirmation) {}
 @DeleteMapping("/me") @Transactional
 Map<String,Object> close(HttpServletRequest r,HttpServletResponse response,@Valid @RequestBody Closure closure) throws java.io.IOException {
  long id=user(r);
  db.update("UPDATE users SET account_status=0,deleted_at=CURRENT_TIMESTAMP,email=?,nickname='已注销用户',name='已注销用户',student_no=NULL,department=NULL,avatar_url=NULL,updated_at=CURRENT_TIMESTAMP WHERE id=?", "deleted-"+id+"-"+UUID.randomUUID()+"@invalid.local",id);
  db.update("DELETE FROM user_roles WHERE user_id=?",id);
  java.nio.file.Files.deleteIfExists(avatars.resolve(id+".png"));
  // All sessions are rejected on their next request because user() checks account state.
  r.getSession(false).invalidate();clearCookie(response);return ok(null);
 }
 private void clearCookie(HttpServletResponse response) {
  response.addHeader("Set-Cookie",ResponseCookie.from("JSESSIONID","").path("/").httpOnly(true).sameSite("Lax").maxAge(0).build().toString());
 }
}
