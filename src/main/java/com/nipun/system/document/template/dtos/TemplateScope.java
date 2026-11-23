package com.nipun.system.document.template.dtos;

public enum TemplateScope {
    /** System templates and the current user's personal templates. */
    ALL,
    /** Admin-managed templates available to everyone. */
    SYSTEM,
    /** Templates owned by the current user. */
    PERSONAL
}
