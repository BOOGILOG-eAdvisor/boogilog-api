package com.boogilog.api.roadmap.school.dto;

import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.DataStatus;

public record UnitResponse(String unitId, String name, String unitType, String college, String department,
                           boolean hasCurriculum, DataStatus dataStatus) {

    public static UnitResponse of(AcademicUnit u, boolean hasCurriculum) {
        return new UnitResponse(u.getUnitId(), u.getDisplayName(), u.getUnitType(), u.getCollegeName(),
                u.getDepartmentName(), hasCurriculum, DataStatus.of(hasCurriculum));
    }
}
