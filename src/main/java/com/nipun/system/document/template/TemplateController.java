package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import com.nipun.system.shared.dtos.PageResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/documents/templates")
public class TemplateController {

    private final TemplateService templateService;

    @RateLimiter(name = "globalLimiter")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<TemplateResponse> createTemplates(
            @RequestBody @Valid TemplateRequest request,
            UriComponentsBuilder uriBuilder
    ) {
        log.debug("Document request received: operation=createTemplates");
        var template = templateService.createTemplate(request);

        var uri = uriBuilder
                .path("/api/documents/templates/{templateId}")
                .buildAndExpand(template.getId())
                .toUri();
        return ResponseEntity.created(uri).body(template);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping
    public ResponseEntity<PageResponse<TemplateResponse>> getAllTemplates(
            @Valid @ModelAttribute TemplateFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllTemplates, page={}, size={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return ResponseEntity.ok(templateService.getAllTemplates(filter, pageable));
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/{templateId}")
    public ResponseEntity<TemplateResponse> getTemplate(
            @PathVariable(name = "templateId") long templateId
    ) {
        log.debug("Document request received: operation=getTemplate, templateId={}", templateId);
        var templateResponse = templateService.getTemplate(templateId);
        return ResponseEntity.ok(templateResponse);
    }

    @RateLimiter(name = "globalLimiter")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{templateId}")
    public ResponseEntity<TemplateResponse> updateTemplate(
            @PathVariable(name = "templateId") long templateId,
            @RequestBody @Valid TemplateRequest request
    ) {
        log.debug("Document request received: operation=updateTemplate, templateId={}", templateId);
        var templateResponse = templateService.updateTemplate(templateId, request);
        return ResponseEntity.ok(templateResponse);
    }

    @RateLimiter(name = "globalLimiter")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{templateId}")
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable(name = "templateId") long templateId
    ) {
        log.debug("Document request received: operation=deleteTemplate, templateId={}", templateId);
        templateService.deleteTemplate(templateId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/me")
    public ResponseEntity<TemplateResponse> createPersonalTemplate(
            @RequestBody @Valid TemplateRequest request,
            UriComponentsBuilder uriBuilder
    ) {
        log.debug("Document request received: operation=createPersonalTemplate");
        var template = templateService.createPersonalTemplate(request);

        var uri = uriBuilder
                .path("/api/documents/templates/{templateId}")
                .buildAndExpand(template.getId())
                .toUri();
        return ResponseEntity.created(uri).body(template);
    }

    @RateLimiter(name = "globalLimiter")
    @PatchMapping("/me/{templateId}")
    public ResponseEntity<TemplateResponse> updatePersonalTemplate(
            @PathVariable(name = "templateId") long templateId,
            @RequestBody @Valid TemplateRequest request
    ) {
        log.debug("Document request received: operation=updatePersonalTemplate, templateId={}", templateId);
        return ResponseEntity.ok(templateService.updatePersonalTemplate(templateId, request));
    }

    @RateLimiter(name = "globalLimiter")
    @DeleteMapping("/me/{templateId}")
    public ResponseEntity<Void> deletePersonalTemplate(
            @PathVariable(name = "templateId") long templateId
    ) {
        log.debug("Document request received: operation=deletePersonalTemplate, templateId={}", templateId);
        templateService.deletePersonalTemplate(templateId);
        return ResponseEntity.noContent().build();
    }
}
