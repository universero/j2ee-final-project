package cn.actiful;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

@SpringBootTest(properties={"actiful.avatar-directory=${java.io.tmpdir}/actiful-test-avatars","spring.datasource.url=jdbc:h2:mem:test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE","spring.datasource.driver-class-name=org.h2.Driver"})
@ActiveProfiles("dev") @AutoConfigureMockMvc
class ProfileTests {
 @Autowired MockMvc mvc; @Autowired JdbcTemplate db;
 @BeforeEach void reset(){
  db.update("UPDATE users SET email='student1@example.edu.cn',name='张同学',nickname='校园漫游者',student_no=NULL,avatar_url=NULL,user_type='STUDENT',department='计算机科学与技术学院',account_status=1,deleted_at=NULL WHERE id=1");
  db.update("UPDATE users SET email='teacher@example.edu.cn',name='李老师',nickname='校园同行者',student_no=NULL,avatar_url=NULL,user_type='TEACHER',department='软件工程学院',account_status=1,deleted_at=NULL WHERE id=2");
  db.update("MERGE INTO user_roles(user_id,role_name) KEY(user_id,role_name) VALUES(1,'USER'),(2,'USER')");
 }
 MockHttpSession login(long id) throws Exception {
  return (MockHttpSession)mvc.perform(post("/api/auth/dev-login").with(csrf()).contentType("application/json").content("{\"userId\":"+id+"}")).andExpect(status().isOk()).andReturn().getRequest().getSession();
 }
 final String edit="{\"nickname\":\"新昵称\",\"name\":\"新姓名\",\"studentNo\":\"001234\",\"userType\":\"TEACHER\",\"department\":\"数学学院\"}";
 @Test void editPersistsAllFieldsAndIsolatesAccounts() throws Exception {
  var first=login(1);var second=login(2);
  mvc.perform(patch("/api/me").session(first).with(csrf()).contentType("application/json").content(edit)).andExpect(status().isOk()).andExpect(jsonPath("$.data.studentNo").value("001234"));
  mvc.perform(get("/api/me").session(first)).andExpect(jsonPath("$.data.name").value("新姓名")).andExpect(jsonPath("$.data.userType").value("TEACHER")).andExpect(jsonPath("$.data.department").value("数学学院"));
  mvc.perform(get("/api/me").session(second)).andExpect(jsonPath("$.data.id").value(2));
 }
 @Test void validatesAndRejectsRoleEscalation() throws Exception {
  var s=login(1);
  mvc.perform(patch("/api/me").session(s).with(csrf()).contentType("application/json").content(edit.replace("001234"," "))).andExpect(status().isBadRequest());
  mvc.perform(patch("/api/me").session(s).with(csrf()).contentType("application/json").content(edit.replace("\"nickname\"","\"roles\":[\"SYSTEM_ADMIN\"],\"nickname\""))).andExpect(status().isBadRequest());
  mvc.perform(patch("/api/me").session(s).contentType("application/json").content(edit)).andExpect(status().isForbidden());
 }
 @Test void logoutRemovesAccess() throws Exception {
  var s=login(1);mvc.perform(post("/api/auth/logout").session(s).with(csrf())).andExpect(status().isOk());
  mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
  Assertions.assertTrue(s.isInvalid());
 }
 @Test void closureRequiresConfirmationAndRevokesOtherSessions() throws Exception {
  var a=login(1);var b=login(1);
  mvc.perform(delete("/api/me").session(a).with(csrf()).contentType("application/json").content("{\"confirmation\":\"wrong\"}")).andExpect(status().isBadRequest());
  mvc.perform(delete("/api/me").session(a).with(csrf()).contentType("application/json").content("{\"confirmation\":\"注销账号\"}")).andExpect(status().isOk());
  mvc.perform(get("/api/me").session(b)).andExpect(status().isUnauthorized());
  Assertions.assertEquals("已注销用户",db.queryForObject("SELECT name FROM users WHERE id=1",String.class));
  mvc.perform(post("/api/auth/dev-login").with(csrf()).contentType("application/json").content("{\"userId\":1}")).andExpect(status().isUnauthorized());
 }
 @Test void anonymousCannotReadOrEdit() throws Exception {
  mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
  mvc.perform(patch("/api/me").with(csrf()).contentType("application/json").content(edit)).andExpect(status().isUnauthorized());
 }

 @Test void avatarUploadCanBeReadAndReset() throws Exception {
  var session=login(2);
  var bytes=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(10,10,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",bytes);
  var file=new org.springframework.mock.web.MockMultipartFile("file","avatar.png","image/png",bytes.toByteArray());
  mvc.perform(multipart("/api/me/avatar").file(file).session(session).with(csrf())).andExpect(status().isOk()).andExpect(jsonPath("$.data.avatarUrl").exists());
  mvc.perform(get("/api/me/avatar").session(session)).andExpect(status().isOk()).andExpect(content().contentType("image/png"));
  mvc.perform(delete("/api/me/avatar").session(session).with(csrf())).andExpect(status().isOk());
  mvc.perform(get("/api/me/avatar").session(session)).andExpect(status().isNotFound());
 }
 @Test void activityListsUseAuthenticatedOwner() throws Exception {
  db.update("DELETE FROM activity_registrations");db.update("DELETE FROM activities");
  db.update("INSERT INTO activities(id,title,created_by,publish_status) VALUES(9,'自己的活动',1,'draft')");
  mvc.perform(get("/api/me/activities").session(login(1))).andExpect(jsonPath("$.data.created[0].id").value("9"));
  mvc.perform(get("/api/me/activities").session(login(2))).andExpect(jsonPath("$.data.created").isEmpty());
 }
}
