package com.boogilog.api.roadmap.senior;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeniorPrivacyRepository extends JpaRepository<SeniorPrivacy, Long> {

    List<SeniorPrivacy> findByVisibility(SeniorPrivacy.Scope visibility);
}
