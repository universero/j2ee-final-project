package cn.actiful;

import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
class RegistrationCodes {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RegistrationCodes.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final int MAX_ATTEMPTS = 5;
    private static final int VALID_MINUTES = 5;

    private final JdbcTemplate db;
    private final JavaMailSender mail;
    private final String sender;
    private final boolean configured;
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec signingKey;

    RegistrationCodes(JdbcTemplate db, JavaMailSender mail,
                      @Value("${spring.mail.username:}") String sender,
                      @Value("${spring.mail.password:}") String password) {
        this.db = db;
        this.mail = mail;
        this.sender = sender;
        this.configured = !sender.isBlank() && !password.isBlank();
        byte[] key = new byte[32];
        random.nextBytes(key);
        this.signingKey = new SecretKeySpec(key, "HmacSHA256");
    }

    enum Purpose {
        REGISTER("注册"), LOGIN("登录");

        final String label;

        Purpose(String label) {
            this.label = label;
        }

        String sessionKey() {
            return RegistrationCodes.class.getName() + "." + name();
        }
    }

    private record Challenge(String studentNo, String email, String nonce, String digest, AtomicInteger attempts) {}

    void requireMail() {
        if (!configured) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_UNAVAILABLE", "邮箱服务尚未配置。");
        }
    }

    void send(Purpose purpose, String studentNo, String email, HttpSession session) {
        requireMail();
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String nonce = UUID.randomUUID().toString();
        String digest = digest(purpose, studentNo, email, nonce, code);
        if (!reserve(purpose, email, digest)) {
            if (purpose == Purpose.REGISTER) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "MAIL_RATE_LIMITED", "发送频率过高，请稍后重试。");
            }
            return;
        }

        try {
            session.setAttribute(purpose.sessionKey(), new Challenge(studentNo, email, nonce, digest, new AtomicInteger()));
        } catch (IllegalStateException expiredSession) {
            return;
        }

        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(email);
        message.setSubject("Actiful " + purpose.label + "验证码");
        message.setText("你的 Actiful " + purpose.label + "验证码是 " + code + "，" + VALID_MINUTES
            + " 分钟内有效。若非本人操作，忽略此邮件即可。");
        try {
            mail.send(message);
        } catch (MailException exception) {
            log.warn("Could not deliver an Actiful {} code ({})", purpose.name(), exception.getClass().getSimpleName());
            if (purpose == Purpose.REGISTER) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "MAIL_SEND_FAILED", "验证码发送失败，请稍后重试。");
            }
        }
    }

    // Serialize reservations in the single Spring Boot instance before making any SMTP calls.
    private synchronized boolean reserve(Purpose purpose, String email, String digest) {
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        if (count("WHERE email=? AND purpose=? AND created_at>?", email, purpose.name(), now.minusMinutes(1)) > 0
            || count("WHERE email=? AND created_at>?", email, now.minusHours(1)) >= 5
            || count("WHERE created_at>?", now.minusHours(1)) >= 120) {
            return false;
        }
        db.update("DELETE FROM email_login_codes WHERE expires_at<?", now.minusDays(1));
        db.update("""
            INSERT INTO email_login_codes(email,purpose,code_hash,expires_at,created_at)
            VALUES(?,?,?,?,?)
            """, email, purpose.name(), digest, now.plusMinutes(VALID_MINUTES), now);
        return true;
    }

    private int count(String condition, Object... args) {
        return db.queryForObject("SELECT COUNT(*) FROM email_login_codes " + condition, Integer.class, args);
    }

    // The database update allows only one use even when requests arrive concurrently.
    void consume(Purpose purpose, String studentNo, String email, String code, HttpSession session) {
        if (session == null || !(session.getAttribute(purpose.sessionKey()) instanceof Challenge challenge)
            || !challenge.studentNo().equals(studentNo) || !challenge.email().equals(email)
            || challenge.attempts().incrementAndGet() > MAX_ATTEMPTS
            || !MessageDigest.isEqual(challenge.digest().getBytes(StandardCharsets.US_ASCII),
                digest(purpose, studentNo, email, challenge.nonce(), code).getBytes(StandardCharsets.US_ASCII))) {
            throw invalidCode();
        }
        LocalDateTime now = LocalDateTime.now(SHANGHAI);
        int changed = db.update("""
            UPDATE email_login_codes SET used_at=?
            WHERE email=? AND purpose=? AND code_hash=? AND used_at IS NULL AND expires_at>?
            """, now, email, purpose.name(), challenge.digest(), now);
        if (changed != 1) throw invalidCode();
    }

    static ApiException invalidCode() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL_CODE", "验证码错误、已过期或重试次数过多。");
    }

    private String digest(Purpose purpose, String studentNo, String email, String nonce, String code) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(signingKey);
            byte[] input = (purpose.name() + "\n" + studentNo + "\n" + email + "\n" + nonce + "\n" + code)
                .getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(mac.doFinal(input));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Cannot initialize email code signing", exception);
        }
    }
}
