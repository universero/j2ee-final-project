package cn.actiful;

import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static cn.actiful.RegistrationCodes.Purpose.LOGIN;
import static cn.actiful.RegistrationCodes.Purpose.REGISTER;

@Service
class StudentAccounts {
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(5);
    private static final int LOGIN_ATTEMPTS = 30;
    private static final int MAX_LOGIN_SOURCES = 4096;

    private final JdbcTemplate db;
    private final RegistrationCodes codes;
    private final TaskExecutor loginMail;
    private final Set<String> schoolEmailDomains;
    private final PasswordEncoder passwords = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final String unknownPassword = passwords.encode(UUID.randomUUID().toString());
    private final Map<String, LoginWindow> attempts = new HashMap<>();

    StudentAccounts(JdbcTemplate db, RegistrationCodes codes,
                    @Qualifier("studentLoginMail") TaskExecutor loginMail,
                    @Value("${actiful.auth.school-email-domains:}") String schoolEmailDomains) {
        this.db = db;
        this.codes = codes;
        this.loginMail = loginMail;
        this.schoolEmailDomains = Arrays.stream(schoolEmailDomains.split(","))
            .map(String::strip)
            .filter(domain -> !domain.isEmpty())
            .map(domain -> domain.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());
    }

    private record LoginWindow(Instant until, int count) {}
    private record Credential(long userId, String email, String passwordHash) {}

    void sendRegistrationCode(String studentNo, String email, HttpSession session) {
        requireSchoolEmail(email);
        codes.send(REGISTER, studentNo, email, session);
    }

    void sendLoginCode(String studentNo, String source, HttpSession session) {
        codes.requireMail();
        reserveLogin(source);
        // Keep account lookup, mailbox throttling and SMTP off the response path.
        try {
            loginMail.execute(() -> credential(studentNo).ifPresent(
                account -> codes.send(LOGIN, studentNo, account.email(), session)));
        } catch (TaskRejectedException busy) {
            // Keep the same response when the bounded mail queue is full.
        }
    }

    @Transactional
    public long register(String name, String studentNo, String email, String password, String code,
                         HttpSession session) {
        requireSchoolEmail(email);
        codes.consume(REGISTER, studentNo, email, code, session);
        String encodedPassword = passwords.encode(password);
        var keys = new GeneratedKeyHolder();
        try {
            db.update(connection -> {
                var statement = connection.prepareStatement("""
                    INSERT INTO users(email,name,nickname,student_no,user_type)
                    VALUES(?,?,?,?,'STUDENT')
                    """, new String[]{"id"});
                statement.setString(1, email);
                statement.setString(2, name);
                statement.setString(3, name);
                statement.setString(4, studentNo);
                return statement;
            }, keys);
            long id = java.util.Objects.requireNonNull(keys.getKey()).longValue();
            db.update("INSERT INTO student_credentials(user_id,student_no,password_hash) VALUES(?,?,?)",
                id, studentNo, encodedPassword);
            db.update("INSERT INTO user_roles(user_id,role_name) VALUES(?,'USER')", id);
            return id;
        } catch (DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "该学号或邮箱已注册。");
        }
    }

    long login(String studentNo, String password, String source) {
        reserveLogin(source);
        Credential credential = credential(studentNo).orElse(null);
        boolean matches = passwords.matches(password, credential == null ? unknownPassword : credential.passwordHash());
        if (!matches || credential == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "学号或密码不正确。");
        }
        return credential.userId();
    }

    long loginWithCode(String studentNo, String code, String source, HttpSession session) {
        reserveLogin(source);
        Credential account = credential(studentNo).orElseThrow(RegistrationCodes::invalidCode);
        codes.consume(LOGIN, studentNo, account.email(), code, session);
        return account.userId();
    }

    private Optional<Credential> credential(String studentNo) {
        return db.query("""
            SELECT u.id,u.email,c.password_hash
            FROM student_credentials c JOIN users u ON c.user_id=u.id
            WHERE c.student_no=? AND u.account_status=1 AND u.deleted_at IS NULL
            """, (rs, row) -> new Credential(rs.getLong("id"), rs.getString("email"),
                rs.getString("password_hash")), studentNo).stream().findFirst();
    }

    private void requireSchoolEmail(String email) {
        if (schoolEmailDomains.isEmpty()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SCHOOL_EMAIL_NOT_CONFIGURED", "学校邮箱注册尚未开放。");
        }
        if (!schoolEmailDomains.contains(email.substring(email.lastIndexOf('@') + 1))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SCHOOL_EMAIL_REQUIRED", "请使用允许的学校邮箱。");
        }
    }

    private synchronized void reserveLogin(String source) {
        Instant now = Instant.now();
        attempts.values().removeIf(window -> !window.until().isAfter(now));
        LoginWindow current = attempts.get(source);
        if ((current == null && attempts.size() >= MAX_LOGIN_SOURCES)
            || (current != null && current.count() >= LOGIN_ATTEMPTS)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "LOGIN_RATE_LIMITED", "登录尝试过多，请稍后重试。");
        }
        attempts.put(source, current == null
            ? new LoginWindow(now.plus(LOGIN_WINDOW), 1)
            : new LoginWindow(current.until(), current.count() + 1));
    }

    static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    static String normalizeStudentNo(String studentNo) {
        return studentNo.toUpperCase(Locale.ROOT);
    }
}
