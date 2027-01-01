package com.boogilog.api.roadmap.school;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 비교과 프로그램 (ERD extracurricular_programs). 2026 가이드북 안내 정보이고, 지금 모집 중이라는 뜻이 아님 */
@Entity
@Table(name = "extracurricular_programs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ExtracurricularProgram {

    private static final Pattern POINTS = Pattern.compile("(\\d+)(?:~(\\d+))?");

    @Id
    private String programId;
    private String programName;
    /** 지원영역: 전공역량강화 / 학습역량강화 / 진로·취업역량강화 / 심리·상담역량강화 / 창업역량강화 */
    private String supportArea;
    /** 활동형태: 특강·워크숍, 소모임·멘토링, 공모전·대회 … */
    private String activityType;
    private String operatingPeriod;
    /** 포인트 안내. "30" 또는 "10~50" */
    private String pointsGuide;
    private String notes;
    private String pdfPage;
    private String recruitmentStatus;
    /** 온라인·오프라인·혼합. 확인 안 됐으면 null */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private DeliveryMode deliveryMode;

    public record Points(int min, int max) {
    }

    /** 포인트 안내를 숫자로. 못 읽는 모양이면 빈 값 */
    public Optional<Points> points() {
        Matcher m = POINTS.matcher(pointsGuide == null ? "" : pointsGuide.replace(" ", ""));
        if (!m.matches()) {
            return Optional.empty();
        }
        int min = Integer.parseInt(m.group(1));
        return Optional.of(new Points(min, m.group(2) == null ? min : Integer.parseInt(m.group(2))));
    }

    /** 포인트가 하나로 정해져 있으면 그 값 */
    public Optional<BigDecimal> fixedPoints() {
        return points().filter(p -> p.min() == p.max()).map(p -> BigDecimal.valueOf(p.min()));
    }
}
