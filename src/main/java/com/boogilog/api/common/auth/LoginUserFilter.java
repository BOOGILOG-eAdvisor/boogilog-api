package com.boogilog.api.common.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * "누가 요청했는지"를 서버가 정한다.
 * 브라우저가 보낸 X-User-Id는 버리고, Authorization: Bearer 토큰이 맞으면 그 userId를 X-User-Id로 넣어 준다.
 * 그래서 컨트롤러들은 지금처럼 @RequestHeader("X-User-Id")를 그대로 쓰면 되고,
 * 로그인 안 한 요청은 X-User-Id가 없어서 401(UNAUTHORIZED)이 된다.
 *
 * boogilog.auth.trust-user-header=true는 자동 테스트(MockMvc)에서만 켠다 (src/test/resources/config/application.yaml).
 * 실제 서버 설정에는 절대 넣지 않는다.
 */
@Component
public class LoginUserFilter extends OncePerRequestFilter {

    public static final String USER_HEADER = "X-User-Id";
    private static final String BEARER = "Bearer ";

    private final TokenService tokenService;
    private final boolean trustUserHeader;

    public LoginUserFilter(TokenService tokenService,
                           @Value("${boogilog.auth.trust-user-header:false}") boolean trustUserHeader) {
        this.tokenService = tokenService;
        this.trustUserHeader = trustUserHeader;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String auth = request.getHeader("Authorization");
        String userId = trustUserHeader ? request.getHeader(USER_HEADER) : null;
        if (auth != null && auth.startsWith(BEARER)) {
            userId = tokenService.verify(auth.substring(BEARER.length()).trim())
                    .map(String::valueOf)
                    .orElse(null);
        }
        chain.doFilter(new LoginUserRequest(request, userId), response);
    }

    private static class LoginUserRequest extends HttpServletRequestWrapper {

        private final String userId;

        LoginUserRequest(HttpServletRequest request, String userId) {
            super(request);
            this.userId = userId;
        }

        @Override
        public String getHeader(String name) {
            return USER_HEADER.equalsIgnoreCase(name) ? userId : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (!USER_HEADER.equalsIgnoreCase(name)) {
                return super.getHeaders(name);
            }
            return userId == null ? Collections.emptyEnumeration() : Collections.enumeration(List.of(userId));
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = new ArrayList<>();
            for (String name : Collections.list(super.getHeaderNames())) {
                if (!USER_HEADER.equalsIgnoreCase(name)) {
                    names.add(name);
                }
            }
            if (userId != null) {
                names.add(USER_HEADER);
            }
            return Collections.enumeration(names);
        }
    }
}
