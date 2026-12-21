package cn.actiful;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:student-auth;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.sql.init.mode=always",
    "spring.sql.init.schema-locations=classpath:dev-schema.sql",
    "spring.mail.username=actiful@example.invalid",
    "spring.mail.password=synthetic-smtp-placeholder",
    "actiful.auth.school-email-domains=Students.Example.Invalid, alumni.example.invalid"
})
@AutoConfigureMockMvc
class StudentAuthTests {
    private static final String PASSWORD = "test-paper-tree-54";
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @MockitoBean JavaMailSender sender;
    @TestBean(name = "studentLoginMail")
    TaskExecutor loginMail;

    static TaskExecutor loginMail() {
        return new SyncTaskExecutor();
    }

    private final Queue<SimpleMailMessage> sent = new ArrayDeque<>();

    @BeforeEach
    void captureMail() {
        doAnswer(invocation -> sent.add(invocation.getArgument(0)))
            .when(sender).send(any(SimpleMailMessage.class));
    }

    @Test
    void registeredStudentCanUseBothLoginsAndManageEnrollment() throws Exception {
        String email = "student-new@students.example.invalid";
        String studentNo = "000478a";
        var registrationSession = new MockHttpSession();
        String code = registrationCode(studentNo, "student-new@STUDENTS.EXAMPLE.INVALID", registrationSession);
        var form = registration(studentNo, email, code);
        postJson("/api/auth/register", new MockHttpSession(), form)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        postJson("/api/auth/register", registrationSession, registration("000478B", email, code))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        MockHttpSession registered = session(postJson("/api/auth/register", registrationSession, form)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.studentNo").value("000478A"))
            .andExpect(jsonPath("$.data.studentLogin").value(true))
            .andExpect(jsonPath("$.data.userType").value("STUDENT"))
            .andExpect(jsonPath("$.data.roles[0]").value("USER")));
        assertTrue(registrationSession.isInvalid());
        assertNotEquals(PASSWORD, db.queryForObject(
            "SELECT password_hash FROM student_credentials WHERE student_no=?", String.class, "000478A"));
        assertEquals(1, usedCodes(email, "REGISTER"));
        postJson("/api/auth/register", registered, form)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));

        mvc.perform(post("/api/activities/9001/registrations").with(csrf()).session(registered))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").value(true));
        assertEquals(email, db.queryForObject("SELECT applicant_email FROM activity_registrations WHERE activity_id=9001",
            String.class));
        mvc.perform(get("/api/me/activities").session(registered))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.joined[0].id").value("9001"));
        postJson("/api/auth/logout", registered, Map.of()).andExpect(status().isOk());
        assertTrue(registered.isInvalid());

        postJson("/api/auth/login", new MockHttpSession(), Map.of("studentNo", studentNo, "password", "wrong password"))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        MockHttpSession passwordLogin = session(
            postJson("/api/auth/login", new MockHttpSession(), Map.of("studentNo", studentNo, "password", PASSWORD))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(email)));
        postJson("/api/auth/logout", passwordLogin, Map.of()).andExpect(status().isOk());

        var loginSession = new MockHttpSession();
        String loginCode = loginCode(studentNo, email, loginSession);
        MockHttpSession emailLogin = session(verifyLoginCode(studentNo, loginCode, loginSession)
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.email").value(email)));
        assertTrue(loginSession.isInvalid());
        assertEquals(1, usedCodes(email, "LOGIN"));
        verifyLoginCode(studentNo, loginCode, emailLogin)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));

        mvc.perform(delete("/api/activities/9001/registrations/me").with(csrf()).session(emailLogin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").value(false));
        mvc.perform(get("/api/me/activities").session(emailLogin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.joined").isEmpty());
        assertEquals(email, db.queryForObject("SELECT applicant_email FROM activity_registrations WHERE activity_id=9001",
            String.class));
    }

    @Test
    void rejectsDomainsThatOnlyResembleAllowedDomains() throws Exception {
        var session = new MockHttpSession();
        for (String domain : new String[]{
            "example.invalid", "sub.students.example.invalid", "notstudents.example.invalid",
            "students.example.invalid.other.invalid"
        }) {
            var form = Map.of("studentNo", "000479", "email", "student@" + domain);
            postJson("/api/auth/email-code", session, form)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SCHOOL_EMAIL_REQUIRED"));
            postJson("/api/auth/register", session, registration("000479", form.get("email"), "123456"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("SCHOOL_EMAIL_REQUIRED"));
        }
        assertTrue(sent.isEmpty());
    }

    @Test
    void duplicateStudentNumberRollsBackTheUserAndCodeConsumption() throws Exception {
        register("000480X", "first@students.example.invalid");
        String secondEmail = "second@alumni.example.invalid";
        var session = new MockHttpSession();
        String code = registrationCode("000480x", secondEmail, session);
        postJson("/api/auth/register", session, registration("000480x", secondEmail, code))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_EXISTS"));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, secondEmail));
        assertEquals(0, usedCodes(secondEmail, "REGISTER"));
    }

    @Test
    void expiredRegistrationCodeAndResendCooldownDoNotCreateAnAccount() throws Exception {
        String email = "expired@students.example.invalid";
        String studentNo = "000481";
        var session = new MockHttpSession();
        String code = registrationCode(studentNo, email, session);
        postJson("/api/auth/email-code", session, Map.of("studentNo", studentNo, "email", email))
            .andExpect(status().isTooManyRequests());
        assertTrue(sent.isEmpty());
        expireCode(email, "REGISTER");
        postJson("/api/auth/register", session, registration(studentNo, email, code))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email));
    }

    @Test
    void loginCodeOnlyGoesToTheBoundEmailAndSendResponseIsGeneric() throws Exception {
        String email = "bound@students.example.invalid";
        String studentNo = "000482";
        register(studentNo, email);
        var session = new MockHttpSession();
        String genericResponse = requestLoginCode("000000", session).andReturn().getResponse().getContentAsString();
        assertTrue(sent.isEmpty());
        postJson("/api/auth/login/email-code", session, Map.of("studentNo", studentNo, "email", "elsewhere@example.invalid"))
            .andExpect(status().isBadRequest());
        assertTrue(sent.isEmpty());
        requestLoginCode(studentNo, session).andExpect(content().string(genericResponse));
        readCode(email, "登录");
        requestLoginCode(studentNo, session).andExpect(content().string(genericResponse));
        assertTrue(sent.isEmpty());
    }

    @Test
    void loginCodeExpiresAndHasLimitedAttempts() throws Exception {
        String email = "expired-login@students.example.invalid";
        String studentNo = "000483";
        register(studentNo, email);
        var session = new MockHttpSession();
        String code = loginCode(studentNo, email, session);
        expireCode(email, "LOGIN");
        verifyLoginCode(studentNo, code, session)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));

        db.update("UPDATE email_login_codes SET created_at=? WHERE email=? AND purpose='LOGIN'", now().minusMinutes(2), email);
        code = loginCode(studentNo, email, session);
        String wrongCode = code.equals("000000") ? "000001" : "000000";
        for (int attempt = 0; attempt < 5; attempt++) {
            verifyLoginCode(studentNo, wrongCode, session)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        }
        verifyLoginCode(studentNo, code, session)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        assertEquals(0, usedCodes(email, "LOGIN"));
    }

    @Test
    void codesAreScopedToRegistrationOrLogin() throws Exception {
        String email = "purpose@students.example.invalid";
        String studentNo = "000484";
        register(studentNo, email);
        db.update("UPDATE email_login_codes SET created_at=? WHERE email=?", now().minusMinutes(2), email);
        var session = new MockHttpSession();
        String registrationCode = registrationCode(studentNo, email, session);
        verifyLoginCode(studentNo, registrationCode, session)
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        var loginSession = new MockHttpSession();
        String loginCode = loginCode(studentNo, email, loginSession);
        postJson("/api/auth/register", loginSession, registration(studentNo, email, loginCode))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
    }

    @Test
    void profileEditingCannotChangeTheLoginIdentity() throws Exception {
        String email = "profile@students.example.invalid";
        MockHttpSession session = register("000485", email);
        var edit = Map.of("name", "学生", "nickname", "小同学", "department", "计算机学院",
            "studentNo", "000486", "userType", "STUDENT");
        mvc.perform(patch("/api/me").with(csrf()).session(session).contentType("application/json")
            .content(json.writeValueAsString(edit)))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("LOGIN_ID_IMMUTABLE"));
        var withEmail = new java.util.HashMap<>(edit);
        withEmail.put("studentNo", "000485");
        withEmail.put("email", "elsewhere@example.invalid");
        mvc.perform(patch("/api/me").with(csrf()).session(session).contentType("application/json")
            .content(json.writeValueAsString(withEmail)))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/me").session(session))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.studentNo").value("000485"))
            .andExpect(jsonPath("$.data.email").value(email));
        postJson("/api/auth/dev-login", session, Map.of("userId", 1)).andExpect(status().isNotFound());
    }

    private MockHttpSession register(String studentNo, String email) throws Exception {
        var session = new MockHttpSession();
        String code = registrationCode(studentNo, email, session);
        return session(postJson("/api/auth/register", session, registration(studentNo, email, code))
            .andExpect(status().isOk()));
    }

    private Map<String, String> registration(String studentNo, String email, String code) {
        return Map.of("name", "测试学生", "studentNo", studentNo, "email", email, "password", PASSWORD, "code", code);
    }

    private ResultActions postJson(String path, MockHttpSession session, Object body) throws Exception {
        return mvc.perform(post(path).with(csrf()).session(session).contentType("application/json")
            .content(json.writeValueAsString(body)));
    }

    private MockHttpSession session(ResultActions result) {
        return (MockHttpSession) result.andReturn().getRequest().getSession(false);
    }

    private String registrationCode(String studentNo, String email, MockHttpSession session) throws Exception {
        postJson("/api/auth/email-code", session, Map.of("studentNo", studentNo, "email", email))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        String normalizedEmail = StudentAccounts.normalizeEmail(email);
        String code = readCode(normalizedEmail, "注册");
        assertNotEquals(code, db.queryForObject(
            "SELECT code_hash FROM email_login_codes WHERE email=? AND purpose='REGISTER' ORDER BY id DESC LIMIT 1",
            String.class, normalizedEmail));
        return code;
    }

    private ResultActions requestLoginCode(String studentNo, MockHttpSession session) throws Exception {
        return postJson("/api/auth/login/email-code", session, Map.of("studentNo", studentNo))
            .andExpect(status().isOk());
    }

    private String loginCode(String studentNo, String email, MockHttpSession session) throws Exception {
        requestLoginCode(studentNo, session);
        return readCode(email, "登录");
    }

    private ResultActions verifyLoginCode(String studentNo, String code, MockHttpSession session) throws Exception {
        return postJson("/api/auth/login/email", session, Map.of("studentNo", studentNo, "code", code));
    }

    private String readCode(String email, String purpose) {
        var message = sent.remove();
        assertArrayEquals(new String[]{email}, message.getTo());
        assertEquals("Actiful " + purpose + "验证码", message.getSubject());
        var match = Pattern.compile("[0-9]{6}").matcher(message.getText());
        assertTrue(match.find());
        return match.group();
    }

    private int usedCodes(String email, String purpose) {
        return db.queryForObject("SELECT COUNT(*) FROM email_login_codes WHERE email=? AND purpose=? AND used_at IS NOT NULL",
            Integer.class, email, purpose);
    }

    private void expireCode(String email, String purpose) {
        db.update("UPDATE email_login_codes SET expires_at=? WHERE email=? AND purpose=?", now().minusSeconds(1), email, purpose);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
    }
}
