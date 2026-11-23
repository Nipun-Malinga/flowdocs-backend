package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.document.template.specification.TemplateSpecification;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages document templates.
 * <p>
 * System templates ({@code owner == null}) are managed by admins and visible to everyone.
 * Personal templates are owned by a single user and only visible to and editable by that user.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TemplateService {
    private final TemplateRepository templateRepository;
    private final TemplateMapper templateMapper;
    private final TemplateSpecification templateSpecification;
    private final UserRepository userRepository;

    @Transactional
    public TemplateResponse createTemplate(TemplateRequest request) {
        log.debug("Document operation started: operation=createTemplate");
        var template = templateMapper.toEntity(request);
        template.setOwner(null);
        template = templateRepository.save(template);
        log.info("System template created: templateId={}", template.getId());
        return templateMapper.toDto(template);
    }

    @Transactional
    public TemplateResponse createPersonalTemplate(TemplateRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=createPersonalTemplate, userId={}", userId);
        var template = templateMapper.toEntity(request);
        template.setOwner(userRepository.getReferenceById(userId));
        template = templateRepository.save(template);
        log.info("Personal template created: templateId={}, userId={}", template.getId(), userId);
        return templateMapper.toDto(template);
    }

    @Transactional(readOnly = true)
    public PageResponse<TemplateResponse> getAllTemplates(TemplateFilter filter, Pageable pageable) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllTemplates, userId={}, page={}, size={}",
                userId, pageable.getPageNumber(), pageable.getPageSize());
        var specification = templateSpecification.buildSpecification(filter, userId);
        var templates = templateRepository.findAll(specification, pageable);

        return PageResponse.from(templates.map(templateMapper::toDto));
    }

    @Transactional(readOnly = true)
    public TemplateResponse getTemplate(long templateId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getTemplate, templateId={}, userId={}", templateId, userId);
        var template = templateRepository.findVisibleById(templateId, userId)
                .orElseThrow(TemplateNotFoundException::new);
        return templateMapper.toDto(template);
    }

    @Transactional
    public TemplateResponse updateTemplate(long templateId, TemplateRequest request) {
        log.debug("Document operation started: operation=updateTemplate, templateId={}", templateId);
        var template = templateRepository.findByIdAndOwnerIsNull(templateId)
                .orElseThrow(TemplateNotFoundException::new);
        template = applyUpdate(template, request);
        log.info("System template updated: templateId={}", templateId);
        return templateMapper.toDto(template);
    }

    @Transactional
    public TemplateResponse updatePersonalTemplate(long templateId, TemplateRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=updatePersonalTemplate, templateId={}, userId={}",
                templateId, userId);
        var template = templateRepository.findByIdAndOwnerId(templateId, userId)
                .orElseThrow(TemplateNotFoundException::new);
        template = applyUpdate(template, request);
        log.info("Personal template updated: templateId={}, userId={}", templateId, userId);
        return templateMapper.toDto(template);
    }

    @Transactional
    public void deleteTemplate(long templateId) {
        log.debug("Document operation started: operation=deleteTemplate, templateId={}", templateId);
        var template = templateRepository.findByIdAndOwnerIsNull(templateId)
                .orElseThrow(TemplateNotFoundException::new);
        templateRepository.delete(template);
        log.info("System template deleted: templateId={}", templateId);
    }

    @Transactional
    public void deletePersonalTemplate(long templateId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=deletePersonalTemplate, templateId={}, userId={}",
                templateId, userId);
        var template = templateRepository.findByIdAndOwnerId(templateId, userId)
                .orElseThrow(TemplateNotFoundException::new);
        templateRepository.delete(template);
        log.info("Personal template deleted: templateId={}, userId={}", templateId, userId);
    }

    private Template applyUpdate(Template template, TemplateRequest request) {
        template.setTitle(request.getTitle());
        template.setTemplate(request.getTemplate());
        return templateRepository.save(template);
    }
}
