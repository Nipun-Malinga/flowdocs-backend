package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.document.template.specification.TemplateSpecification;
import com.nipun.system.shared.dtos.PageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class TemplateService {
    private final TemplateRepository templateRepository;
    private final TemplateMapper templateMapper;
    private final TemplateSpecification templateSpecification;

    public TemplateResponse createTemplate(TemplateRequest request) {
        log.debug("Document operation started: operation=createTemplate");
        var template = templateMapper.toEntity(request);
        template = templateRepository.save(template);
        log.info("Template created: templateId={}", template.getId());
        return templateMapper.toDto(template);
    }

    public List<TemplateResponse> getAllTemplates() {
        log.debug("Document operation started: operation=getAllTemplates");
        var templates = templateRepository.findAll();
        return templates.stream().map(templateMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<TemplateResponse> getAllTemplates(TemplateFilter filter, Pageable pageable) {
        log.debug("Document operation started: operation=getAllTemplates, page={}, size={}",
                pageable.getPageNumber(), pageable.getPageSize());
        var specification = templateSpecification.buildSpecification(filter);
        var templates = templateRepository.findAll(specification, pageable);

        return PageResponse.from(templates.map(templateMapper::toDto));
    }

    @Cacheable(value = "documentTemplate", key = "#templateId")
    public TemplateResponse getTemplate(long templateId) {
        log.debug("Document operation started: operation=getTemplate, templateId={}", templateId);
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        return templateMapper.toDto(template);
    }

    @CachePut(value = "documentTemplate", key = "#templateId")
    public TemplateResponse updateTemplate(long templateId, TemplateRequest request) {
        log.debug("Document operation started: operation=updateTemplate, templateId={}", templateId);
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        template.setTitle(request.getTitle());
        template.setTemplate(request.getTemplate());

        template = templateRepository.save(template);
        log.info("Template updated: templateId={}", templateId);
        return templateMapper.toDto(template);
    }

    @CacheEvict(value = "documentTemplate", key = "#templateId")
    public void deleteTemplate(long templateId) {
        log.debug("Document operation started: operation=deleteTemplate, templateId={}", templateId);
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        templateRepository.delete(template);
        log.info("Template deleted: templateId={}", templateId);
    }
}
