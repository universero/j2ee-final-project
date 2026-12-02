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
 public DevLoginController(ProfileController profiles){this.profiles=profiles;}
 public record Login(long userId) {}
 @PostMapping("/api/auth/dev-login") Map<String,Object> login(@RequestBody Login body,HttpServletRequest r) {
  if(body.userId()!=1 && body.userId()!=2) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  var old=r.getSession(false);if(old!=null)old.invalidate();
  r.getSession(true).setAttribute("userId",body.userId());
  profiles.user(r);return ProfileController.ok(profiles.profile(body.userId()));
 }
}
