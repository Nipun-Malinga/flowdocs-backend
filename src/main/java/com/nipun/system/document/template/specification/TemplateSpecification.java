package com.nipun.system.document.template.specification;

import com.nipun.system.document.template.Template;
import com.nipun.system.document.template.dtos.TemplateFilter;
import com.nipun.system.document.template.dtos.TemplateScope;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class TemplateSpecification {

    public static Specification<Template> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.equal(root.get("title"), title);
    }

    public static Specification<Template> isSystem() {
        return (root, query, cb) -> cb.isNull(root.get("owner"));
    }

    public static Specification<Template> ownedBy(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), userId);
    }

    public static Specification<Template> visibleTo(Long userId) {
        return (root, query, cb) -> cb.or(
                cb.isNull(root.get("owner")),
                cb.equal(root.get("owner").get("id"), userId)
        );
    }

    public Specification<Template> buildSpecification(TemplateFilter filter, Long userId) {
        var scope = filter.scope() == null ? TemplateScope.ALL : filter.scope();
        var scopeSpec = switch (scope) {
            case SYSTEM -> isSystem();
            case PERSONAL -> ownedBy(userId);
            case ALL -> visibleTo(userId);
        };
        return Specification.where(hasTitle(filter.title())).and(scopeSpec);
    }
}
