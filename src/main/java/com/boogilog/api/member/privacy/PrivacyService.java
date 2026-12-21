package com.boogilog.api.member.privacy;

import com.boogilog.api.member.privacy.dto.PrivacyRequest;
import com.boogilog.api.member.privacy.dto.PrivacyResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PrivacyService {

    private final MemberPrivacyRepository privacyRepository;

    /** 저장한 적 없으면 기본값(전부 비공개)을 보여 준다. 저장은 하지 않음. */
    public PrivacySetting find(Long userId) {
        return privacyRepository.findById(userId).orElseGet(() -> PrivacySetting.defaultsFor(userId));
    }

    public PrivacyResponse get(Long userId) {
        return PrivacyResponse.from(find(userId));
    }

    /** 없으면 만들고 있으면 바꾼다 (PUT) */
    @Transactional
    public PrivacyResponse save(Long userId, PrivacyRequest req) {
        PrivacySetting setting = privacyRepository.findById(userId)
                .orElseGet(() -> privacyRepository.save(PrivacySetting.defaultsFor(userId)));
        setting.update(req.visibility(),
                Boolean.TRUE.equals(req.showStudentNumber()),
                Boolean.TRUE.equals(req.showCourseCompletions()),
                Boolean.TRUE.equals(req.showProgramPoints()));
        return PrivacyResponse.from(setting);
    }
}
