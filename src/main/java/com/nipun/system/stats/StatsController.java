package com.nipun.system.stats;

import com.nipun.system.stats.dtos.SidebarStatsResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/stats")
@Tag(name = "Stats", description = "Statistics for the authenticated user")
public class StatsController {
    private final StatsService statsService;

    @RateLimiter(name = "globalLimiter")
    @GetMapping
    @Operation(summary = "Get sidebar counts", description = "Get document, favorite, shared, recent and combined trash counts in one request. Requires authentication.")
    public ResponseEntity<SidebarStatsResponse> getSidebarStats() {
        return ResponseEntity.ok(statsService.getSidebarStats());
    }
}
