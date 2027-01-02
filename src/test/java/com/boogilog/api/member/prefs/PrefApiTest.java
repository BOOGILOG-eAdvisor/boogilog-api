package com.boogilog.api.member.prefs;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
class PrefApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    @DisplayName("화면 설정을 저장하고 다시 읽는다. 모르는 키는 404")
    void saveAndRead() throws Exception {
        mvc.perform(get("/me/prefs/programs").header("X-User-Id", "3")).andExpect(status().isNoContent());
        mvc.perform(put("/me/prefs/programs").header("X-User-Id", "3").contentType(MediaType.APPLICATION_JSON)
                .content("{\"saved\":[1,2]}")).andExpect(status().isNoContent());
        mvc.perform(put("/me/prefs/programs").header("X-User-Id", "3").contentType(MediaType.APPLICATION_JSON)
                .content("{\"saved\":[3]}")).andExpect(status().isNoContent());
        mvc.perform(get("/me/prefs/programs").header("X-User-Id", "3"))
                .andExpect(status().isOk()).andExpect(content().json("{\"saved\":[3]}"));
        mvc.perform(get("/me/prefs/password").header("X-User-Id", "3")).andExpect(status().isNotFound());
    }
}
