package com.nipun.system.stats.dtos;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Sidebar counts for the authenticated user")
public record SidebarStatsResponse(
        @Schema(description = "Non-trashed documents owned by the user") long documents,
        @Schema(description = "Favorite non-trashed documents owned by the user") long favorites,
        @Schema(description = "Non-trashed documents shared with the user") long shared,
        @Schema(description = "Total documents in Recent, which lists owned non-trashed documents sorted by update time")
        long recent,
        @Schema(description = "Trashed owned documents plus trashed branches of owned documents") long trash
) {
}
