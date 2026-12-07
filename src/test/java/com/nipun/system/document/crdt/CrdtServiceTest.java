package com.nipun.system.document.crdt;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.branch.BranchRepository;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.content.Content;
import com.nipun.system.document.version.Version;
import com.nipun.system.document.version.VersionRepository;
import com.nipun.system.document.version.exceptions.VersionNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CrdtServiceTest {
    private static final UUID DOCUMENT_ID = new UUID(0, 1);
    private static final UUID BRANCH_ID = new UUID(0, 2);
    private static final UUID VERSION_ID = new UUID(0, 3);
    private static final LocalDateTime EARLIER = LocalDateTime.of(2026, 1, 1, 0, 0);

    @Mock
    private BranchRepository branchRepository;
    @Mock
    private VersionRepository versionRepository;

    @InjectMocks
    private CrdtService crdtService;

    private Document document;
    private Branch branch;

    @BeforeEach
    void setUp() {
        document = new Document();
        document.setPublicId(DOCUMENT_ID);
        document.setUpdatedAt(EARLIER);

        branch = new Branch();
        branch.setPublicId(BRANCH_ID);
        branch.setDocument(document);
        branch.setContent(Content.builder().content("branch content").build());
        branch.setUpdatedAt(EARLIER);
    }

    @Nested
    class GetContent {
        @Test
        void returnsBranchContentWhenBranchIsActive() {
            when(branchRepository.findActiveByPublicIds(DOCUMENT_ID, BRANCH_ID)).thenReturn(Optional.of(branch));

            var response = crdtService.getContent(DOCUMENT_ID, BRANCH_ID);

            assertEquals("branch content", response.getContent());
        }

        @Test
        void throwsBranchNotFoundExceptionWhenNoActiveBranchMatches() {
            when(branchRepository.findActiveByPublicIds(DOCUMENT_ID, BRANCH_ID)).thenReturn(Optional.empty());

            assertThrows(BranchNotFoundException.class, () -> crdtService.getContent(DOCUMENT_ID, BRANCH_ID));
        }
    }

    @Nested
    class UpdateContent {
        @Test
        void replacesContentAndBumpsBranchAndDocumentTimestamps() {
            when(branchRepository.findActiveByPublicIds(DOCUMENT_ID, BRANCH_ID)).thenReturn(Optional.of(branch));

            crdtService.updateContent(DOCUMENT_ID, BRANCH_ID, "new content");

            assertEquals("new content", branch.getBranchContent());
            assertTrue(branch.getUpdatedAt().isAfter(EARLIER));
            assertTrue(document.getUpdatedAt().isAfter(EARLIER));
        }

        @Test
        void throwsBranchNotFoundExceptionAndLeavesContentWhenNoActiveBranchMatches() {
            when(branchRepository.findActiveByPublicIds(DOCUMENT_ID, BRANCH_ID)).thenReturn(Optional.empty());

            assertThrows(BranchNotFoundException.class,
                    () -> crdtService.updateContent(DOCUMENT_ID, BRANCH_ID, "new content"));

            assertEquals("branch content", branch.getBranchContent());
        }
    }

    @Nested
    class GetVersionContent {
        @Test
        void returnsVersionContentWhenVersionBelongsToDocument() {
            var version = new Version();
            version.setPublicId(VERSION_ID);
            version.setContent(Content.builder().content("version content").build());
            when(versionRepository.findByPublicIdAndBranchDocumentPublicId(VERSION_ID, DOCUMENT_ID))
                    .thenReturn(Optional.of(version));

            var response = crdtService.getVersionContent(DOCUMENT_ID, VERSION_ID);

            assertEquals("version content", response.getContent());
        }

        @Test
        void throwsVersionNotFoundExceptionWhenVersionDoesNotBelongToDocument() {
            when(versionRepository.findByPublicIdAndBranchDocumentPublicId(VERSION_ID, DOCUMENT_ID))
                    .thenReturn(Optional.empty());

            assertThrows(VersionNotFoundException.class, () -> crdtService.getVersionContent(DOCUMENT_ID, VERSION_ID));
        }
    }
}
