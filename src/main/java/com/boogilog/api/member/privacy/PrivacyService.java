package com.boogilog.api.member.privacy;

import com.boogilog.api.common.ApiException;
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
        if (req.fieldVisibility() != null) {
            for (String key : req.fieldVisibility().keySet()) {
                if (!PrivacyFields.KEYS.contains(key)) {
                    throw ApiException.invalid("모르는 공개 항목이에요: " + key);
                }
            }
        }
        setting.updateV2(req.displayNameMode(), req.fieldVisibility(), req.smallGroupGuard());
        return PrivacyResponse.from(setting);
    }
}
