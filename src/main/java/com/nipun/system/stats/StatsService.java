package com.nipun.system.stats;

import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.stats.dtos.SidebarStatsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StatsService {
    private final StatsRepository statsRepository;

    @Transactional(readOnly = true)
    public SidebarStatsResponse getSidebarStats() {
        var counts = statsRepository.getSidebarCounts(UserIdUtils.getUserIdFromContext());
        // Recent uses the same document set, ordered by updatedAt rather than filtered by date.
        return new SidebarStatsResponse(counts.getDocuments(), counts.getFavorites(), counts.getShared(),
                counts.getDocuments(), counts.getTrash());
    }
}
