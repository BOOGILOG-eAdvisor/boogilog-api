package com.boogilog.api.common.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 로그인 토큰. 모양: base64("userId.만료시각") + "." + 서명(HMAC-SHA256).
 * 서버 비밀키(JWT_SECRET)로 서명하니까 브라우저에서 userId를 바꾸면 서명이 안 맞아 거부된다.
 */
@Component
public class TokenService {

    private static final Duration VALID_FOR = Duration.ofDays(7);
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;

    public TokenService(@Value("${boogilog.auth.secret}") String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("boogilog.auth.secret(JWT_SECRET)은 32자 이상이어야 해요");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(Long userId) {
        long expiresAt = Instant.now().plus(VALID_FOR).getEpochSecond();
        String payload = ENCODER.encodeToString((userId + "." + expiresAt).getBytes(StandardCharsets.UTF_8));
        return payload + "." + ENCODER.encodeToString(sign(payload));
    }

    /** 서명이 맞고 만료 전이면 userId. 아니면 비어 있음 */
    public Optional<Long> verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 2 || !MessageDigest.isEqual(sign(parts[0]), DECODER.decode(parts[1]))) {
                return Optional.empty();
            }
            String[] body = new String(DECODER.decode(parts[0]), StandardCharsets.UTF_8).split("\\.");
            if (body.length != 2 || Instant.now().getEpochSecond() > Long.parseLong(body[1])) {
                return Optional.empty();
            }
            return Optional.of(Long.parseLong(body[0]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
