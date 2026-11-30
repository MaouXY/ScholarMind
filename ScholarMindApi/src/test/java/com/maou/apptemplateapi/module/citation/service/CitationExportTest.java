package com.maou.apptemplateapi.module.citation.service;

import com.maou.apptemplateapi.common.exception.BusinessException;
import com.maou.apptemplateapi.common.exception.ErrorCode;
import com.maou.apptemplateapi.common.security.CurrentUser;
import com.maou.apptemplateapi.module.citation.entity.CitationRecord;
import com.maou.apptemplateapi.module.citation.enums.CitationStyle;
import com.maou.apptemplateapi.module.citation.mapper.CitationRecordMapper;
import com.maou.apptemplateapi.module.literature.entity.Literature;
import com.maou.apptemplateapi.module.literature.service.LiteratureService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitationExportTest {

    private static final Long FIRST_ID = 2121010405823217666L;
    private static final Long SECOND_ID = 2121010405823217667L;

    @Mock private CitationRecordMapper citationRecordMapper;
    @Mock private LiteratureService literatureService;
    @Spy private CitationFormatter citationFormatter = new CitationFormatter();
    @InjectMocks private CitationService service;

    @BeforeEach
    void authenticate() {
        CurrentUser user = CurrentUser.builder().principalId(42L).roleCode("STUDENT").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @EnumSource(CitationStyle.class)
    void exportsCurrentLiteratureWithoutDependingOnSavedCitations(CitationStyle style) {
        Literature literature = literature(FIRST_ID, "当前论文的最新题名");
        when(literatureService.requireReadableLiterature(eq(FIRST_ID), any(), eq("citation-export")))
                .thenReturn(literature);
        String expected = citationFormatter.format(literature, style);

        String exported = service.exportText(style.name(), FIRST_ID);

        assertTrue(exported.contains(style.getLabel()));
        assertTrue(exported.contains("条目数: 1"));
        assertEquals("[1] " + expected, exported.lines().filter(line -> line.startsWith("[")).findFirst().orElseThrow());
        verifyNoInteractions(citationRecordMapper);
    }

    @ParameterizedTest
    @EnumSource(CitationStyle.class)
    void changingLiteratureChangesExportedCitation(CitationStyle style) {
        when(literatureService.requireReadableLiterature(eq(FIRST_ID), any(), eq("citation-export")))
                .thenReturn(literature(FIRST_ID, "第一篇论文"));
        when(literatureService.requireReadableLiterature(eq(SECOND_ID), any(), eq("citation-export")))
                .thenReturn(literature(SECOND_ID, "第二篇论文"));

        String first = service.exportText(style.name(), FIRST_ID);
        String second = service.exportText(style.name(), SECOND_ID);

        assertTrue(first.contains("第一篇论文"));
        assertFalse(first.contains("第二篇论文"));
        assertTrue(second.contains("第二篇论文"));
        assertFalse(second.contains("第一篇论文"));
        verifyNoInteractions(citationRecordMapper);
    }

    @Test
    void stillExportsSavedCollectionWhenNoLiteratureIsSpecified() {
        CitationRecord first = new CitationRecord();
        first.setCitationText("李明. 已收藏的第一篇[J]. 期刊, 2024.");
        CitationRecord second = new CitationRecord();
        second.setCitationText("张伟. 已收藏的第二篇[J]. 期刊, 2025.");
        when(citationRecordMapper.selectList(any())).thenReturn(List.of(first, second));

        String exported = service.exportText("GB_T_7714");

        assertTrue(exported.contains("条目数: 2"));
        assertTrue(exported.contains("[1] " + first.getCitationText()));
        assertTrue(exported.contains("[2] " + second.getCitationText()));
        verifyNoInteractions(literatureService);
    }

    @Test
    void rejectsExportWhenLiteratureIsNotReadable() {
        when(literatureService.requireReadableLiterature(eq(FIRST_ID), any(), eq("citation-export")))
                .thenThrow(new BusinessException(ErrorCode.LITERATURE_ACCESS_DENIED));

        BusinessException failure = assertThrows(BusinessException.class,
                () -> service.exportText("APA", FIRST_ID));

        assertEquals(ErrorCode.LITERATURE_ACCESS_DENIED, failure.getErrorCode());
        verifyNoInteractions(citationRecordMapper);
    }

    @Test
    void rejectsUnsupportedStyleBeforeLoadingLiterature() {
        BusinessException failure = assertThrows(BusinessException.class,
                () -> service.exportText("UNKNOWN", FIRST_ID));

        assertEquals(ErrorCode.CITATION_STYLE_INVALID, failure.getErrorCode());
        verifyNoInteractions(literatureService, citationRecordMapper);
    }

    private Literature literature(Long id, String title) {
        Literature literature = new Literature();
        literature.setId(id);
        literature.setTitle(title);
        literature.setAuthor("李明");
        literature.setSource("测试期刊");
        literature.setPublishDate(LocalDate.of(2026, 11, 30));
        return literature;
    }
}
