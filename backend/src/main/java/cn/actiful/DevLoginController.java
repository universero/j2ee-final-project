package cn.actiful;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @Profile("dev")
public class DevLoginController {
 private final ProfileController profiles;
 private final org.springframework.jdbc.core.JdbcTemplate db;
 private final boolean showcase;
 public DevLoginController(ProfileController profiles,org.springframework.jdbc.core.JdbcTemplate db,
     org.springframework.core.env.Environment environment){
  this.profiles=profiles;
  this.db=db;
  this.showcase=environment.matchesProfiles("showcase");
 }
 public record Login(long userId) {}
 @PostMapping("/api/auth/dev-login") Map<String,Object> login(@RequestBody Login body,HttpServletRequest r) {
  long id=body.userId();
  if(id!=1 && id!=2) {
   // Only resolve the predefined demo aliases, never an arbitrary user ID.
   if(!showcase || (id!=-503 && id!=-515 && id!=-1)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
   id=db.queryForList("SELECT id FROM users WHERE email=? AND account_status=1 AND deleted_at IS NULL",
      Long.class,"campus"+(-id)+"@demo.invalid").stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  }
  var old=r.getSession(false);if(old!=null)old.invalidate();
  r.getSession(true).setAttribute("userId",id);
  profiles.user(r);return ProfileController.ok(profiles.profile(id));
 }
}
