package com.boogilog.api.member.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 8, max = 64) String password,
        /** 실명 */
        @NotBlank @Size(max = 80) String displayName,
        /** 실명을 다른 학생에게 보일지. 안 보내거나 false면 별명(없으면 익명)으로 보인다 */
        Boolean showRealName
) {
}
