package com.nipun.system.document.template.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TemplateResponse {
    private long id;

    private String title;

    private String template;

    /** {@code true} when the template is owned by the current user, {@code false} for system templates. */
    private boolean personal;
}
