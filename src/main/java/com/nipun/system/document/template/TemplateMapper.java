package com.nipun.system.document.template;

import com.nipun.system.document.template.dtos.TemplateRequest;
import com.nipun.system.document.template.dtos.TemplateResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TemplateMapper {
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    Template toEntity(TemplateRequest request);

    @Mapping(source = "id", target = "id")
    @Mapping(target = "personal", expression = "java(template.isPersonal())")
    TemplateResponse toDto(Template template);
}
