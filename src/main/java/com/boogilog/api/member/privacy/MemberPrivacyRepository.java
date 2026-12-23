package com.boogilog.api.member.privacy;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberPrivacyRepository extends JpaRepository<PrivacySetting, Long> {
}
