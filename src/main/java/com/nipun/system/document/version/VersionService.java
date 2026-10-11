package com.nipun.system.document.version;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.branch.BranchRepository;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.diff.DiffUtils;
import com.nipun.system.document.diff.dtos.DiffResponse;
import com.nipun.system.document.permission.PermissionUtils;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.document.version.dtos.VersionFilter;
import com.nipun.system.document.version.dtos.VersionResponse;
import com.nipun.system.document.version.exceptions.VersionNotFoundException;
import com.nipun.system.document.version.specification.VersionSpecification;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.dtos.PaginatedData;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import lombok.AllArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@AllArgsConstructor
@Service
public class VersionService {

    private final DocumentRepository documentRepository;
    private final VersionRepository versionRepository;

    private final VersionMapper versionMapper;
    private final VersionSpecification versionSpecification;

    private final DiffUtils diffUtils;

    private final VersionFactory versionFactory;

    private final UserRepository userRepository;
    private final BranchRepository branchRepository;


    @Transactional
    public VersionResponse createNewVersion(
            UUID documentId,
            UUID branchId,
            String title,
            Status status
    ) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        PermissionUtils.checkUserCanWrite(userId, document);

        var user = userRepository.findById(userId).orElseThrow();

        var branch = document.getBranch(branchId);

        if (branch == null)
            throw new BranchNotFoundException();

        var version = versionFactory.createNewVersion(branch, user, branch.getBranchContent(), title, status);

        version = versionRepository.save(version);

        return versionMapper.toDto(version);
    }

    @Transactional(readOnly = true)
    public PageResponse<VersionResponse> getAllDocumentVersions(
            UUID documentId, VersionFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        var document = documentRepository.findByPublicId(documentId).orElseThrow(DocumentNotFoundException::new);
        var specification = versionSpecification.buildSpecification(document.getId(), filter);

        if (PermissionUtils.isUnauthorizedUser(userId, document))
            specification = specification.and(VersionSpecification.hasStatus(Status.PUBLIC));

        var versions = versionRepository.findAll(specification, pageable);
        return PageResponse.from(versions.map(versionMapper::toDto));
    }

    @Transactional(readOnly = true)
    public PaginatedData getAllDocumentVersions(UUID documentId, int pageNumber, int size) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository.findByPublicId(documentId).orElseThrow(DocumentNotFoundException::new);

        PageRequest pageRequest = PageRequest.of(pageNumber, size);

        Page<Version> versions = PermissionUtils.isUnauthorizedUser(userId, document)
                ? versionRepository.findAllByBranchDocumentIdAndStatusPublic(document.getId(), pageRequest)
                : versionRepository.findAllByBranchDocumentId(document.getId(), pageRequest);

        var versionDtoList = versions.stream()
                .map(versionMapper::toDto)
                .toList();

        return new PaginatedData(
                versionDtoList,
                pageNumber,
                size,
                versions.getTotalPages(),
                versions.getTotalElements(),
                versions.hasNext(),
                versions.hasPrevious()
        );
    }

    @PreAuthorize("@documentReadAuthorization.checkVersionAccess(#documentId, #versionId)")
    @Cacheable(value = "document_version_contents", key = "{#documentId, #versionId}")
    @Transactional(readOnly = true)
    public ContentResponse getVersionContent(UUID documentId, UUID versionId) {
        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        var version = versionRepository
                .findDocumentBranchVersion(versionId, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        if (version.getStatus().equals(Status.PUBLIC))
            return new ContentResponse(version.getVersionContent());

        var userId = UserIdUtils.getUserIdFromContext();

        if (PermissionUtils.isUnauthorizedUser(userId, document))
            throw new UnauthorizedDocumentException();

        return new ContentResponse(version.getVersionContent());
    }

    @Transactional
    public void mergeVersionToBranch(UUID documentId, UUID branchId, UUID versionId) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        PermissionUtils.checkUserCanWrite(userId, document);

        var branch = branchRepository
                .findByPublicIdAndDocumentId(branchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        var version = versionRepository
                .findByPublicIdAndBranchDocumentId(versionId, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        branch.setBranchContent(version.getVersionContent());
        // Content is a separate entity; dirty both parents so @UpdateTimestamp runs.
        var updatedAt = LocalDateTime.now();
        branch.setUpdatedAt(updatedAt);
        document.setUpdatedAt(updatedAt);

        branchRepository.save(branch);
    }

    @PreAuthorize("@documentReadAuthorization.checkVersionDiffAccess(#documentId, #base, #compare)")
    @Cacheable(value = "document_version_diffs", key = "{#documentId, #base, #compare}")
    @Transactional(readOnly = true)
    public DiffResponse getVersionDiffs(UUID documentId, UUID base, UUID compare) {
        var document = documentRepository.findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        var baseVersion = versionRepository
                .findDocumentBranchVersion(base, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        var compareVersion = versionRepository
                .findDocumentBranchVersion(compare, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        if (baseVersion.getStatus().equals(Status.PUBLIC) && compareVersion.getStatus().equals(Status.PUBLIC))
            return diffUtils.buildDiffResponse(baseVersion.getVersionContent(), compareVersion.getVersionContent());

        var userId = UserIdUtils.getUserIdFromContext();

        if (PermissionUtils.isUnauthorizedUser(userId, document))
            throw new UnauthorizedDocumentException();

        return diffUtils.buildDiffResponse(baseVersion.getVersionContent(), compareVersion.getVersionContent());
    }
}
