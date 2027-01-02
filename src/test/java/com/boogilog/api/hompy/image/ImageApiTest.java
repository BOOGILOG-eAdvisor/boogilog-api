package com.boogilog.api.hompy.image;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ImageApiTest {

    @Autowired
    MockMvc mvc;

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    @Test
    @DisplayName("사진을 올리면 url 로 다시 볼 수 있고, 사진이 아닌 파일은 막는다")
    void uploadAndGet() throws Exception {
        MvcResult r = mvc.perform(multipart("/me/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", PNG))
                        .header("X-User-Id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").exists())
                .andReturn();
        String url = r.getResponse().getContentAsString().replaceAll(".*\"url\":\"([^\"]+)\".*", "$1");
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));

        mvc.perform(multipart("/me/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", "hello world!!".getBytes()))
                        .header("X-User-Id", "1"))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/me/images").file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
                .andExpect(status().is4xxClientError());
    }
}
