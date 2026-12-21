package com.boogilog.api.roadmap.school;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 졸업요건 수치 규칙 (ERD graduation_requirements).
 * verification_status 가 VERIFIED 인 것만 엔진이 쓴다.
 */
@Entity
@Table(name = "graduation_requirements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GraduationRequirement {

    public static final String VERIFIED = "VERIFIED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    /** null 이면 모든 학과·트랙 공통 */
    private String academicUnitId;
    private Integer admissionYearFrom;
    private Integer admissionYearTo;
    private String completionType;
    private String admissionType;
    @Column(nullable = false)
    private String requirementKey;
    @Column(nullable = false)
    private String comparisonOperator;
    @Column(nullable = false, precision = 9, scale = 2)
    private BigDecimal requirementValue;
    @Column(nullable = false)
    private String valueUnit;
    private String sourceSheet;
    private Integer sourceRow;
    @Column(nullable = false)
    private String verificationStatus;
    private String ruleNote;

    public boolean appliesTo(int admissionYear, String unitId) {
        boolean yearOk = (admissionYearFrom == null || admissionYear >= admissionYearFrom)
                && (admissionYearTo == null || admissionYear <= admissionYearTo);
        boolean unitOk = academicUnitId == null || academicUnitId.equals(unitId);
        return yearOk && unitOk;
    }
}
