package com.boogilog.api.roadmap.school;

import com.boogilog.api.common.ApiException;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** 검색 API 공통: ?keyword=&page=0&size=20 */
final class PageParams {

    static final int MAX_SIZE = 100;

    private PageParams() {
    }

    static Pageable of(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw ApiException.invalid("page는 0 이상, size는 1~" + MAX_SIZE + "로 적어 주세요");
        }
        return PageRequest.of(page, size);
    }

    /** 띄어쓰기와 대소문자는 무시하고 찾는다. 비어 있으면 "" (전체) */
    static String normalize(String text) {
        return text == null ? "" : text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
