package com.nipun.system.document.folder;

import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.folder.dtos.FolderRequest;
import com.nipun.system.document.folder.dtos.FolderResponse;
import com.nipun.system.document.folder.exceptions.FolderNotFoundException;
import com.nipun.system.shared.config.SecurityConfig;
import com.nipun.system.shared.filters.JwtAuthenticationFilter;
import com.nipun.system.shared.services.JwtService;
import com.nipun.system.user.UserDetailsServiceImpl;
import com.nipun.system.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = FolderController.class, properties = "client.url=http://localhost:3000")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
@WithMockUser
class FolderControllerTest {
    private static final UUID FOLDER = new UUID(0, 1);
    private static final UUID DOCUMENT = new UUID(0, 2);
    private static final UUID TARGET = new UUID(0, 3);
    private static final String FOLDER_PATH = "/api/documents/folders/" + FOLDER;
    private static final String DOCUMENT_PATH = "/api/documents/" + DOCUMENT + "/folders/" + FOLDER;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private FolderService service;
    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private JwtService jwtService;

    @Test
    void listsFoldersIncludingTheirParentIds() throws Exception {
        var root = new FolderResponse(FOLDER, null, "Projects", LocalDateTime.of(2026, 1, 1, 0, 0));
        var child = new FolderResponse(TARGET, FOLDER, "Planning", LocalDateTime.of(2026, 1, 1, 0, 0));
        when(service.getFolders()).thenReturn(List.of(root, child));
        mvc.perform(get("/api/documents/folders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(FOLDER.toString()))
                .andExpect(jsonPath("$[1].parentFolderId").value(FOLDER.toString()));
    }

    @Test
    void requiresAuthenticationToListFolders() throws Exception {
        mvc.perform(get("/api/documents/folders").with(anonymous()))
                .andExpect(status().isUnauthorized());
        verify(service, never()).getFolders();
    }

    @Test
    void createsRootAndSubfoldersWithPublicUuidLocation() throws Exception {
        var folder = new FolderResponse(TARGET, null, "Notes", LocalDateTime.of(2026, 1, 1, 0, 0));
        when(service.createFolder(any())).thenReturn(folder);
        mvc.perform(post("/api/documents/folders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Notes\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/documents/folders/" + TARGET))
                .andExpect(jsonPath("$.id").value(TARGET.toString()));

        folder.setParentFolderId(FOLDER);
        when(service.createSubFolder(eq(FOLDER), any())).thenReturn(folder);
        mvc.perform(post(FOLDER_PATH).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Notes\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentFolderId").value(FOLDER.toString()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsMissingOrBlankFolderName(String name) throws Exception {
        String body = name == null ? "{}" : "{\"name\":\"" + name + "\"}";
        mvc.perform(post("/api/documents/folders").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        mvc.perform(post(FOLDER_PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verify(service, never()).createFolder(any(FolderRequest.class));
        verify(service, never()).createSubFolder(any(), any());
    }

    @Test
    void removesAndMovesDocumentReturningDocumentResponse() throws Exception {
        var document = new DocumentResponse();
        document.setId(DOCUMENT);
        when(service.removeDocumentFromFolder(FOLDER, DOCUMENT)).thenReturn(document);
        when(service.moveDocument(FOLDER, DOCUMENT, TARGET)).thenReturn(document);

        mvc.perform(delete(DOCUMENT_PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT.toString()));
        mvc.perform(patch(DOCUMENT_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetFolderId\":\"" + TARGET + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(DOCUMENT.toString()));
    }

    @Test
    void requiresValidDocumentMoveDestination() throws Exception {
        for (var body : new String[]{"{}", "{\"targetFolderId\":null}", "{\"targetFolderId\":\"bad-uuid\"}"}) {
            mvc.perform(patch(DOCUMENT_PATH + "/move").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(service, never()).moveDocument(any(), any(), any());
    }

    @Test
    void movesFolderToParentOrRoot() throws Exception {
        var folder = new FolderResponse(FOLDER, TARGET, "Notes", null);
        when(service.moveFolder(FOLDER, TARGET)).thenReturn(folder);
        mvc.perform(patch(FOLDER_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentFolderId\":\"" + TARGET + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.parentFolderId").value(TARGET.toString()));

        folder.setParentFolderId(null);
        when(service.moveFolder(FOLDER, null)).thenReturn(folder);
        mvc.perform(patch(FOLDER_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentFolderId\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(FOLDER.toString()))
                .andExpect(jsonPath("$.parentFolderId").isEmpty());
    }

    @Test
    void deletesFolderWithNoResponseBody() throws Exception {
        mvc.perform(delete(FOLDER_PATH)).andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void returnsNotFoundForMissingOrInaccessibleResources() throws Exception {
        doThrow(new FolderNotFoundException()).when(service).removeFolder(FOLDER);
        when(service.moveFolder(FOLDER, TARGET)).thenThrow(new FolderNotFoundException());
        when(service.removeDocumentFromFolder(FOLDER, DOCUMENT)).thenThrow(new DocumentNotFoundException());
        when(service.moveDocument(FOLDER, DOCUMENT, TARGET)).thenThrow(new DocumentNotFoundException());

        mvc.perform(delete(FOLDER_PATH)).andExpect(status().isNotFound());
        mvc.perform(patch(FOLDER_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentFolderId\":\"" + TARGET + "\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(DOCUMENT_PATH)).andExpect(status().isNotFound());
        mvc.perform(patch(DOCUMENT_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetFolderId\":\"" + TARGET + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsBadRequestForFolderCycle() throws Exception {
        when(service.moveFolder(FOLDER, FOLDER)).thenThrow(new IllegalArgumentException("Invalid folder move"));
        mvc.perform(patch(FOLDER_PATH + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentFolderId\":\"" + FOLDER + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void requiresAuthenticationForEveryNewEndpoint() throws Exception {
        mvc.perform(delete(FOLDER_PATH).with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(delete(DOCUMENT_PATH).with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(patch(FOLDER_PATH + "/move").with(anonymous()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentFolderId\":null}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(DOCUMENT_PATH + "/move").with(anonymous()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetFolderId\":\"" + TARGET + "\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }
}
