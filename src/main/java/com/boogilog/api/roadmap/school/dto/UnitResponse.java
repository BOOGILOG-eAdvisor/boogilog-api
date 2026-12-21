package com.boogilog.api.roadmap.school.dto;

import com.boogilog.api.roadmap.school.AcademicUnit;

public record UnitResponse(String unitId, String name, String unitType, String college, String department,
                           boolean hasCurriculum) {

    public static UnitResponse of(AcademicUnit u, boolean hasCurriculum) {
        return new UnitResponse(u.getUnitId(), u.getDisplayName(), u.getUnitType(), u.getCollegeName(),
                u.getDepartmentName(), hasCurriculum);
    }
}
