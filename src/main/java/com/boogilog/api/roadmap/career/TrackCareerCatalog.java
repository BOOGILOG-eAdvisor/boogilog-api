package com.boogilog.api.roadmap.career;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 트랙가이드북 진로 표 (careers/track_careers.tsv). 학교 자료라 바뀌지 않아서 DB 대신 파일을 한 번 읽어 둔다.
 * 파일은 tools/seed/extract_track_careers.py 로 만든다.
 */
@Component
public class TrackCareerCatalog {

    private static final String FILE = "careers/track_careers.tsv";
    private static final String HEADER = "unit_id\t";

    private final List<TrackCareer> careers;

    public TrackCareerCatalog() {
        try (InputStream in = new ClassPathResource(FILE).getInputStream()) {
            careers = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#") && !line.startsWith(HEADER))
                    .map(line -> line.split("\t"))
                    .map(c -> new TrackCareer(c[0], Integer.parseInt(c[1]), c[2]))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("진로 자료를 읽지 못했어요: " + FILE, e);
        }
    }

    /** 파일에 적힌 순서(트랙 → 목표양성인력 → 진출 분야) 그대로 */
    public List<TrackCareer> all() {
        return careers;
    }
}
