package com.nipun.system.document.template.specification;

import com.nipun.system.document.template.Template;
import com.nipun.system.document.template.dtos.TemplateFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class TemplateSpecification {

    public static Specification<Template> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.equal(root.get("title"), title);
    }

    public Specification<Template> buildSpecification(TemplateFilter filter) {
        return hasTitle(filter.title());
    }
}
