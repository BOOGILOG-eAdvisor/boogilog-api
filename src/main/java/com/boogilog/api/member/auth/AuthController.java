package com.boogilog.api.member.auth;

import com.boogilog.api.member.auth.dto.AuthResponse;
import com.boogilog.api.member.auth.dto.LoginRequest;
import com.boogilog.api.member.auth.dto.SignupRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "회원", description = "회원가입, 로그인. 받은 token을 Authorization: Bearer {token}으로 보내요")
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "회원가입", description = "비밀번호 8자 이상. 가입하면 바로 로그인된 token을 줘요. 이미 있는 이메일이면 409")
    @PostMapping("/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse signup(@Valid @RequestBody SignupRequest request) {
        return authService.signup(request);
    }

    @Operation(summary = "로그인", description = "틀리면 401 LOGIN_FAILED. token은 7일 동안 쓸 수 있어요")
    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
