package cn.actiful;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
@Configuration
public class SecurityConfig {
 @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
  var repository = new HttpSessionCsrfTokenRepository(); repository.setHeaderName("X-CSRF-Token");
  return http.authorizeHttpRequests(a -> a.anyRequest().permitAll())
   .csrf(c -> c.csrfTokenRepository(repository))
   .formLogin(f -> f.disable()).httpBasic(b -> b.disable()).logout(l -> l.disable())
   .build();
 }
}
