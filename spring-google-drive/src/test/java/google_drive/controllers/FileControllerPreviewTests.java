package google_drive.controllers;

import google_drive.dtos.res.PreviewResource;
import google_drive.security.AuthenticatedUser;
import google_drive.services.FileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class FileControllerPreviewTests {
    private final FileService fileService = mock(FileService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(new AuthenticatedUser("user", "user@example.com"), null));
        mockMvc = MockMvcBuilders.standaloneSetup(new FileController(fileService))
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();
    }

    @Test
    void returnsInlinePreviewHeadersAndStreamsBody() throws Exception {
        when(fileService.preview(eq("file"), eq("user"), eq(null))).thenReturn(resource(200, null));
        MockHttpServletResponse response = mockMvc.perform(get("/api/arquivos/file/preview")
                .principal(new UsernamePasswordAuthenticationToken(new AuthenticatedUser("user", "user@example.com"), null)))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("inline")))
            .andReturn().getResponse();
        assertFalse(response.getContentAsString().isBlank());
    }

    @Test
    void forwardsRangeAndReturnsPartialResponse() throws Exception {
        when(fileService.preview(eq("file"), eq("user"), eq("bytes=0-1"))).thenReturn(resource(206, "bytes 0-1/10"));
        mockMvc.perform(get("/api/arquivos/file/preview")
                .header(HttpHeaders.RANGE, "bytes=0-1")
                .principal(new UsernamePasswordAuthenticationToken(new AuthenticatedUser("user", "user@example.com"), null)))
            .andExpect(status().isPartialContent())
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 0-1/10"));
        verify(fileService).preview("file", "user", "bytes=0-1");
    }

    @Test
    void sanitizesHeaderInjectionInFileName() throws Exception {
        when(fileService.preview(eq("file"), eq("user"), eq(null))).thenReturn(new PreviewResource(
            200, new ByteArrayInputStream(new byte[]{1}), "text/plain", "1", null, null, null, null, "evil\r\nX-Injected: true.txt"));
        String disposition = mockMvc.perform(get("/api/arquivos/file/preview")
                .principal(new UsernamePasswordAuthenticationToken(new AuthenticatedUser("user", "user@example.com"), null)))
            .andReturn().getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
        org.junit.jupiter.api.Assertions.assertFalse(disposition.contains("\r"));
        org.junit.jupiter.api.Assertions.assertFalse(disposition.contains("\n"));
    }

    private PreviewResource resource(int status, String range) {
        return new PreviewResource(status, new ByteArrayInputStream(new byte[]{1, 2, 3}), "image/png", "3", range, null, null, null, "imagem.png");
    }
}
