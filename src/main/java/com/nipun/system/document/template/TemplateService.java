package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.document.template.specification.TemplateSpecification;
import com.nipun.system.shared.dtos.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Service
public class TemplateService {
    private final TemplateRepository templateRepository;
    private final TemplateMapper templateMapper;
    private final TemplateSpecification templateSpecification;

    public TemplateResponse createTemplate(TemplateRequest request) {
        var template = templateMapper.toEntity(request);
        return templateMapper.toDto(templateRepository.save(template));
    }

    public List<TemplateResponse> getAllTemplates() {
        var templates = templateRepository.findAll();
        return templates.stream().map(templateMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<TemplateResponse> getAllTemplates(TemplateFilter filter, Pageable pageable) {
        var specification = templateSpecification.buildSpecification(filter);
        var templates = templateRepository.findAll(specification, pageable);

        return PageResponse.from(templates.map(templateMapper::toDto));
    }

    @Cacheable(value = "documentTemplate", key = "#templateId")
    public TemplateResponse getTemplate(long templateId) {
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        return templateMapper.toDto(template);
    }

    @CachePut(value = "documentTemplate", key = "#templateId")
    public TemplateResponse updateTemplate(long templateId, TemplateRequest request) {
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        template.setTitle(request.getTitle());
        template.setTemplate(request.getTemplate());

        return templateMapper.toDto(templateRepository.save(template));
    }

    @CacheEvict(value = "documentTemplate", key = "#templateId")
    public void deleteTemplate(long templateId) {
        var template = templateRepository.findById(templateId).orElseThrow(TemplateNotFoundException::new);
        templateRepository.delete(template);
    }
}
