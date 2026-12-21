package com.boogilog.api.roadmap;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RoadmapConfig {

    /** "이번 학기"를 정할 때 쓰는 시계. 테스트에서 날짜를 고정할 수 있게 빈으로 둔다. */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
