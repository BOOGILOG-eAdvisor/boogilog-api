package com.boogilog.api.member.auth;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.common.auth.TokenService;
import com.boogilog.api.member.auth.dto.AuthResponse;
import com.boogilog.api.member.auth.dto.LoginRequest;
import com.boogilog.api.member.auth.dto.SignupRequest;
import com.boogilog.api.member.privacy.DisplayNameMode;
import com.boogilog.api.member.privacy.MemberPrivacyRepository;
import com.boogilog.api.member.privacy.PrivacySetting;
import com.boogilog.api.member.user.MemberUserRepository;
import com.boogilog.api.member.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberUserRepository userRepository;
    private final TokenService tokenService;
    private final MemberPrivacyRepository privacyRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 비밀번호는 BCrypt 해시로만 저장한다 */
    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "이미 가입한 이메일이에요");
        }
        User user = userRepository.save(new User(
                email, passwordEncoder.encode(request.password()), request.displayName().trim(), false));
        PrivacySetting privacy = PrivacySetting.defaultsFor(user.getId());
        privacy.updateV2(Boolean.TRUE.equals(request.showRealName()) ? DisplayNameMode.REAL : DisplayNameMode.NICK,
                null, null);
        privacyRepository.save(privacy);
        return new AuthResponse(tokenService.issue(user.getId()), user.getId(), user.getDisplayName());
    }

    /** 이메일이 없을 때와 비밀번호가 틀릴 때 같은 메시지 (어느 쪽인지 알려 주지 않음) */
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .filter(u -> matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "LOGIN_FAILED", "이메일 또는 비밀번호가 맞지 않아요"));
        return new AuthResponse(tokenService.issue(user.getId()), user.getId(), user.getDisplayName());
    }

    private boolean matches(String raw, String hash) {
        // 해시가 아닌 값('-' 등)이 들어 있으면 로그인 불가
        return hash != null && hash.startsWith("$2") && passwordEncoder.matches(raw, hash);
    }
}
