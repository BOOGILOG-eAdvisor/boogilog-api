package com.boogilog.api.roadmap.school;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GraduationRequirementRepository extends JpaRepository<GraduationRequirement, Long> {

    List<GraduationRequirement> findByVerificationStatus(String verificationStatus);
}
