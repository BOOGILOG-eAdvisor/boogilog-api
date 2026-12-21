package com.boogilog.api.roadmap.school;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 과목 마스터 (ERD course_catalog). */
@Entity
@Table(name = "course_catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseCatalog {

    @Id
    private String courseCode;
    private String courseName;
    private String nameStatus;
}
