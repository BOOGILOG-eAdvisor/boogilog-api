package com.boogilog.api.ai;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AiApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    @DisplayName("키가 없으면 규칙 기반 추천을 같은 모양으로 준다")
    void ruleFallback() throws Exception {
        mvc.perform(get("/ai/status")).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(get("/me/ai/advice").header("X-User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RULE"))
                .andExpect(jsonPath("$.items").isArray());
        mvc.perform(post("/me/ai/portfolio").header("X-User-Id", "1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":\"백엔드 개발자\",\"items\":[\"학식 알림 웹 프로젝트\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RULE"));
        mvc.perform(get("/me/ai/advice").header("X-User-Id", "99")).andExpect(status().isNotFound());
    }
}
