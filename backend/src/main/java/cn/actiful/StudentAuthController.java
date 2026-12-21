package cn.actiful;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class StudentAuthController {
    private final StudentAccounts accounts;
    private final ProfileController profiles;

    StudentAuthController(StudentAccounts accounts, ProfileController profiles) {
        this.accounts = accounts;
        this.profiles = profiles;
    }

    private static final String STUDENT_NO = "[A-Za-z0-9-]{1,50}";
    private static final String CODE = "[0-9]{6}";

    record RegistrationCode(@NotBlank @Pattern(regexp=STUDENT_NO) String studentNo,
                            @NotBlank @Email @Size(max=191) String email) {}
    record Registration(
        @NotBlank @Size(max=50) String name,
        @NotBlank @Pattern(regexp=STUDENT_NO) String studentNo,
        @NotBlank @Email @Size(max=191) String email,
        @NotBlank @Size(min=8,max=128) String password,
        @NotBlank @Pattern(regexp=CODE) String code
    ) {}
    record Login(@NotBlank @Pattern(regexp=STUDENT_NO) String studentNo,
                 @NotBlank @Size(max=128) String password) {}
    record LoginCodeRequest(@NotBlank @Pattern(regexp=STUDENT_NO) String studentNo) {}
    record CodeLogin(@NotBlank @Pattern(regexp=STUDENT_NO) String studentNo,
                     @NotBlank @Pattern(regexp=CODE) String code) {}

    @PostMapping("/email-code")
    Map<String, Object> emailCode(@Valid @RequestBody RegistrationCode form, HttpServletRequest request) {
        accounts.sendRegistrationCode(StudentAccounts.normalizeStudentNo(form.studentNo()),
            StudentAccounts.normalizeEmail(form.email()), request.getSession(true));
        return ProfileController.ok(null);
    }

    @PostMapping("/register")
    Map<String, Object> register(@Valid @RequestBody Registration form, HttpServletRequest request) {
        long id = accounts.register(form.name().strip(), StudentAccounts.normalizeStudentNo(form.studentNo()),
            StudentAccounts.normalizeEmail(form.email()), form.password(), form.code(), request.getSession(false));
        return profiles.startSession(id, request);
    }

    @PostMapping("/login")
    Map<String, Object> login(@Valid @RequestBody Login form, HttpServletRequest request) {
        long id = accounts.login(StudentAccounts.normalizeStudentNo(form.studentNo()),
            form.password(), request.getRemoteAddr());
        return profiles.startSession(id, request);
    }

    @PostMapping("/login/email-code")
    Map<String, Object> loginCode(@Valid @RequestBody LoginCodeRequest form, HttpServletRequest request) {
        accounts.sendLoginCode(StudentAccounts.normalizeStudentNo(form.studentNo()), request.getRemoteAddr(),
            request.getSession(true));
        return ProfileController.ok(null);
    }

    @PostMapping("/login/email")
    Map<String, Object> loginWithCode(@Valid @RequestBody CodeLogin form, HttpServletRequest request) {
        long id = accounts.loginWithCode(StudentAccounts.normalizeStudentNo(form.studentNo()),
            form.code(), request.getRemoteAddr(), request.getSession(false));
        return profiles.startSession(id, request);
    }
}
