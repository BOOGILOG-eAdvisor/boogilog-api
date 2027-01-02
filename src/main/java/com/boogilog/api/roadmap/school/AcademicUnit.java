package com.boogilog.api.roadmap.school;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 학과·학부·전공·트랙 마스터 (ERD academic_units). 예: T038 웹공학 트랙 */
@Entity
@Table(name = "academic_units")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AcademicUnit {

    @Id
    private String unitId;
    private String collegeName;
    private String departmentName;
    private String unitName;
    private String unitType;
    private Integer referenceYear;
    private String pdfPage;
    private String reviewStatus;
    private Boolean selectionEligible;

    /** 트랙이면 true, 학과·전공·학부면 false */
    public boolean isTrack() {
        return "트랙".equals(unitType);
    }

    /** 상상력인재학부처럼 트랙을 아직 안 정한 학부 (소속 학부 이름이 따로 없음) */
    public boolean isUndecided() {
        return "학부".equals(unitType) && departmentName == null;
    }

    /** 컴퓨터공학부처럼 아래에 트랙이 있는 학부 */
    public boolean isTrackParent() {
        return "학부".equals(unitType) && departmentName != null;
    }

    /** 화면에 보여줄 이름. 트랙은 "웹공학" → "웹공학트랙" */
    public String getDisplayName() {
        return isTrack() ? unitName + "트랙" : unitName;
    }
}
