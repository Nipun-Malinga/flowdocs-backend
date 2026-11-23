package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import com.nipun.system.document.template.dtos.TemplateScope;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.document.template.specification.TemplateSpecification;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.User;
import com.nipun.system.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Template Service Unit Test")
class TemplateServiceTest {

    @Mock
    private TemplateRepository templateRepository;

    @Mock
    private TemplateMapper templateMapper;

    @Mock
    private TemplateSpecification templateSpecification;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TemplateService templateService;

    private MockedStatic<UserIdUtils> userIdUtils;

    private final long templateId = 1L;
    private final Long userId = 10L;
    private User user;
    private Template systemTemplate;
    private Template personalTemplate;
    private TemplateRequest templateRequest;
    private TemplateResponse systemResponse;
    private TemplateResponse personalResponse;

    @BeforeEach
    void setup() {
        userIdUtils = mockStatic(UserIdUtils.class);
        userIdUtils.when(UserIdUtils::getUserIdFromContext).thenReturn(userId);

        user = new User();
        user.setId(userId);

        templateRequest = new TemplateRequest("Test Template", "{\"type\":\"doc\"}");

        systemTemplate = new Template();
        systemTemplate.setId(templateId);
        systemTemplate.setTitle("Test Template");
        systemTemplate.setTemplate("{\"type\":\"doc\"}");

        personalTemplate = new Template();
        personalTemplate.setId(2L);
        personalTemplate.setTitle("My Template");
        personalTemplate.setTemplate("{\"type\":\"doc\"}");
        personalTemplate.setOwner(user);

        systemResponse = new TemplateResponse(templateId, "Test Template", "{\"type\":\"doc\"}", false);
        personalResponse = new TemplateResponse(2L, "My Template", "{\"type\":\"doc\"}", true);
    }

    @AfterEach
    void tearDown() {
        userIdUtils.close();
    }

    @Nested
    @DisplayName("Create Template Tests")
    class CreateTemplateTests {

        @Test
        @DisplayName("Admin create should produce a system template without owner")
        void shouldCreateSystemTemplate() {
            var entity = new Template();
            when(templateMapper.toEntity(templateRequest)).thenReturn(entity);
            when(templateRepository.save(entity)).thenReturn(systemTemplate);
            when(templateMapper.toDto(systemTemplate)).thenReturn(systemResponse);

            var result = templateService.createTemplate(templateRequest);

            assertThat(result.isPersonal()).isFalse();
            assertThat(entity.getOwner()).isNull();
            verify(userRepository, never()).getReferenceById(any());
        }

        @Test
        @DisplayName("Personal create should set the current user as owner")
        void shouldCreatePersonalTemplate() {
            var entity = new Template();
            when(templateMapper.toEntity(templateRequest)).thenReturn(entity);
            when(userRepository.getReferenceById(userId)).thenReturn(user);
            when(templateRepository.save(entity)).thenReturn(personalTemplate);
            when(templateMapper.toDto(personalTemplate)).thenReturn(personalResponse);

            var result = templateService.createPersonalTemplate(templateRequest);

            assertThat(result.isPersonal()).isTrue();
            assertThat(entity.getOwner()).isSameAs(user);
        }
    }

    @Nested
    @DisplayName("Get Templates Tests")
    class GetTemplatesTests {

        @Test
        @DisplayName("Should list templates using a specification scoped to the current user")
        @SuppressWarnings("unchecked")
        void shouldListTemplatesScopedToUser() {
            var filter = new TemplateFilter(null, TemplateScope.ALL);
            var pageable = PageRequest.of(0, 20);
            Specification<Template> spec = (root, query, cb) -> null;

            when(templateSpecification.buildSpecification(filter, userId)).thenReturn(spec);
            when(templateRepository.findAll(spec, pageable))
                    .thenReturn(new PageImpl<>(List.of(systemTemplate, personalTemplate), pageable, 2));
            when(templateMapper.toDto(systemTemplate)).thenReturn(systemResponse);
            when(templateMapper.toDto(personalTemplate)).thenReturn(personalResponse);

            PageResponse<TemplateResponse> result = templateService.getAllTemplates(filter, pageable);

            assertThat(result).isNotNull();
            verify(templateSpecification).buildSpecification(filter, userId);
        }

        @Test
        @DisplayName("Should return a visible template")
        void shouldGetVisibleTemplate() {
            when(templateRepository.findVisibleById(templateId, userId)).thenReturn(Optional.of(systemTemplate));
            when(templateMapper.toDto(systemTemplate)).thenReturn(systemResponse);

            assertThat(templateService.getTemplate(templateId).getId()).isEqualTo(templateId);
        }

        @Test
        @DisplayName("Should hide templates not visible to the user (other users' personal templates)")
        void shouldHideInvisibleTemplate() {
            when(templateRepository.findVisibleById(99L, userId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> templateService.getTemplate(99L))
                    .isInstanceOf(TemplateNotFoundException.class);
            verify(templateMapper, never()).toDto(any());
        }
    }

    @Nested
    @DisplayName("Update Template Tests")
    class UpdateTemplateTests {

        @Test
        @DisplayName("Admin should update a system template")
        void shouldUpdateSystemTemplate() {
            var request = new TemplateRequest("Updated", "{\"type\":\"doc\",\"content\":[]}");
            when(templateRepository.findByIdAndOwnerIsNull(templateId)).thenReturn(Optional.of(systemTemplate));
            when(templateRepository.save(systemTemplate)).thenReturn(systemTemplate);
            when(templateMapper.toDto(systemTemplate)).thenReturn(systemResponse);

            templateService.updateTemplate(templateId, request);

            assertThat(systemTemplate.getTitle()).isEqualTo("Updated");
            assertThat(systemTemplate.getTemplate()).isEqualTo("{\"type\":\"doc\",\"content\":[]}");
        }

        @Test
        @DisplayName("Admin update should not touch personal templates")
        void adminUpdateShouldRejectPersonalTemplate() {
            when(templateRepository.findByIdAndOwnerIsNull(2L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> templateService.updateTemplate(2L, templateRequest))
                    .isInstanceOf(TemplateNotFoundException.class);
            verify(templateRepository, never()).save(any());
        }

        @Test
        @DisplayName("Owner should update their personal template")
        void shouldUpdatePersonalTemplate() {
            var request = new TemplateRequest("Renamed", "{}");
            when(templateRepository.findByIdAndOwnerId(2L, userId)).thenReturn(Optional.of(personalTemplate));
            when(templateRepository.save(personalTemplate)).thenReturn(personalTemplate);
            when(templateMapper.toDto(personalTemplate)).thenReturn(personalResponse);

            templateService.updatePersonalTemplate(2L, request);

            assertThat(personalTemplate.getTitle()).isEqualTo("Renamed");
        }

        @Test
        @DisplayName("Non-owner should not update someone else's personal template")
        void nonOwnerShouldNotUpdatePersonalTemplate() {
            when(templateRepository.findByIdAndOwnerId(3L, userId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> templateService.updatePersonalTemplate(3L, templateRequest))
                    .isInstanceOf(TemplateNotFoundException.class);
            verify(templateRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Delete Template Tests")
    class DeleteTemplateTests {

        @Test
        @DisplayName("Admin should delete a system template")
        void shouldDeleteSystemTemplate() {
            when(templateRepository.findByIdAndOwnerIsNull(templateId)).thenReturn(Optional.of(systemTemplate));

            templateService.deleteTemplate(templateId);

            verify(templateRepository).delete(systemTemplate);
        }

        @Test
        @DisplayName("Admin delete should not touch personal templates")
        void adminDeleteShouldRejectPersonalTemplate() {
            when(templateRepository.findByIdAndOwnerIsNull(2L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> templateService.deleteTemplate(2L))
                    .isInstanceOf(TemplateNotFoundException.class);
            verify(templateRepository, never()).delete(any(Template.class));
        }

        @Test
        @DisplayName("Owner should delete their personal template")
        void shouldDeletePersonalTemplate() {
            when(templateRepository.findByIdAndOwnerId(2L, userId)).thenReturn(Optional.of(personalTemplate));

            templateService.deletePersonalTemplate(2L);

            verify(templateRepository).delete(personalTemplate);
        }

        @Test
        @DisplayName("Non-owner should not delete someone else's personal template")
        void nonOwnerShouldNotDeletePersonalTemplate() {
            when(templateRepository.findByIdAndOwnerId(3L, userId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> templateService.deletePersonalTemplate(3L))
                    .isInstanceOf(TemplateNotFoundException.class);
            verify(templateRepository, never()).delete(any(Template.class));
        }
    }
}
