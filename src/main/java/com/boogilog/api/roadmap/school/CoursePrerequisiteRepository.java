package com.boogilog.api.roadmap.school;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursePrerequisiteRepository extends JpaRepository<CoursePrerequisite, CoursePrerequisite.Key> {

    List<CoursePrerequisite> findByVerificationStatus(String verificationStatus);
}
