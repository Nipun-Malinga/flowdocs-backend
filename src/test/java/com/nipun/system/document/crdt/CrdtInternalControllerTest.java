package com.nipun.system.document.crdt;

import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.shared.config.SecurityConfig;
import com.nipun.system.shared.filters.JwtAuthenticationFilter;
import com.nipun.system.shared.services.JwtService;
import com.nipun.system.user.UserDetailsServiceImpl;
import com.nipun.system.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CrdtInternalController.class,
        properties = {"client.url=http://localhost:3000", "crdt.internal-secret=" + CrdtInternalControllerTest.SECRET})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class CrdtInternalControllerTest {
    static final String SECRET = "test-internal-secret";
    private static final UUID DOCUMENT = new UUID(0, 1);
    private static final UUID BRANCH = new UUID(0, 2);
    private static final UUID VERSION = new UUID(0, 3);
    private static final String PATH = "/api/internal/crdt/documents/" + DOCUMENT + "/branches/" + BRANCH;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CrdtService service;
    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private JwtService jwtService;

    @Test
    void rejectsMissingSecret() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsWrongSecret() throws Exception {
        mvc.perform(get(PATH).header(InternalSecretFilter.HEADER, "wrong"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser
    void rejectsRegularAuthenticatedUsers() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void returnsContentWithValidSecret() throws Exception {
        when(service.getContent(DOCUMENT, BRANCH)).thenReturn(new ContentResponse("{\"type\":\"doc\"}"));
        mvc.perform(get(PATH).header(InternalSecretFilter.HEADER, SECRET))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("{\"type\":\"doc\"}"));
    }

    @Test
    void storesLargeContentWithValidSecret() throws Exception {
        var large = "a".repeat(50_000);
        mvc.perform(put(PATH).header(InternalSecretFilter.HEADER, SECRET)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + large + "\"}"))
                .andExpect(status().isNoContent());
        verify(service).updateContent(eq(DOCUMENT), eq(BRANCH), any());
    }

    @Test
    void returnsNotFoundForMissingBranch() throws Exception {
        when(service.getContent(DOCUMENT, BRANCH)).thenThrow(new BranchNotFoundException());
        mvc.perform(get(PATH).header(InternalSecretFilter.HEADER, SECRET))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsVersionContentWithValidSecret() throws Exception {
        when(service.getVersionContent(DOCUMENT, VERSION)).thenReturn(new ContentResponse("{\"type\":\"doc\"}"));
        mvc.perform(get("/api/internal/crdt/documents/" + DOCUMENT + "/versions/" + VERSION)
                        .header(InternalSecretFilter.HEADER, SECRET))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("{\"type\":\"doc\"}"));
    }

    @Test
    void rejectsVersionContentWithoutSecret() throws Exception {
        mvc.perform(get("/api/internal/crdt/documents/" + DOCUMENT + "/versions/" + VERSION))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
