package com.maou.apptemplateapi.module.citation.controller;

import com.maou.apptemplateapi.common.exception.BusinessException;
import com.maou.apptemplateapi.common.exception.ErrorCode;
import com.maou.apptemplateapi.common.exception.GlobalExceptionHandler;
import com.maou.apptemplateapi.module.citation.service.CitationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CitationExportControllerTest {

    private final CitationService service = mock(CitationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CitationController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void passesExactLiteratureIdAndStyleToSingleExport() throws Exception {
        Long id = 2121010405823217666L;
        String text = "条目数: 1\n[1] 李明 (2026). 当前论文. 测试期刊.";
        when(service.exportText("APA", id)).thenReturn(text);

        mvc.perform(get("/api/v1/citations/export").param("style", "APA").param("literatureId", id.toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/plain;charset=UTF-8"))
                .andExpect(content().bytes(text.getBytes(StandardCharsets.UTF_8)))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("2121010405823217666")));
        verify(service).exportText("APA", id);
    }

    @Test
    void keepsCollectionExportForRequestsWithoutLiteratureId() throws Exception {
        when(service.exportText("GB_T_7714", null)).thenReturn("已收藏引用列表");

        mvc.perform(get("/api/v1/citations/export"))
                .andExpect(status().isOk())
                .andExpect(content().bytes("已收藏引用列表".getBytes(StandardCharsets.UTF_8)));
        verify(service).exportText("GB_T_7714", null);
    }

    @Test
    void returnsBusinessErrorInsteadOfAttachmentForUnreadableLiterature() throws Exception {
        when(service.exportText("APA", 42L))
                .thenThrow(new BusinessException(ErrorCode.LITERATURE_ACCESS_DENIED));

        mvc.perform(get("/api/v1/citations/export").param("style", "APA").param("literatureId", "42"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value(ErrorCode.LITERATURE_ACCESS_DENIED.getCode()))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION));
    }
}
