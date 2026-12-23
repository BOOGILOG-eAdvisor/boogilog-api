package com.boogilog.api.member.profile.dto;

import com.boogilog.api.roadmap.student.StudentTrack;
import java.util.List;

public record TrackResponse(
        String track1,
        String track2
) {
    public static TrackResponse from(List<StudentTrack> tracks) {
        String t1 = null;
        String t2 = null;
        for (StudentTrack t : tracks) {
            if (t.getTrackSlot() == 1) {
                t1 = t.getAcademicUnitId();
            } else if (t.getTrackSlot() == 2) {
                t2 = t.getAcademicUnitId();
            }
        }
        return new TrackResponse(t1, t2);
    }
}
