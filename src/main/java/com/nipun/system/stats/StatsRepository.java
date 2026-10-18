package com.nipun.system.stats;

import com.nipun.system.document.base.Document;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface StatsRepository extends Repository<Document, Long> {

    @Query(value = """
            select count(case when d.trashed_at is null then 1 end) as documents,
                   count(case when d.trashed_at is null and d.favorite = true then 1 end) as favorites,
                   (select count(*)
                    from shared_documents s
                    join documents shared_document on shared_document.id = s.document_id
                    where s.user_id = :userId and shared_document.trashed_at is null) as shared,
                   count(case when d.trashed_at is not null then 1 end) +
                   (select count(*)
                    from document_branches b
                    join documents branch_document on branch_document.id = b.document_id
                    where branch_document.owner_id = :userId and b.trashed_at is not null) as trash
            from documents d
            where d.owner_id = :userId
            """, nativeQuery = true)
    SidebarCounts getSidebarCounts(@Param("userId") Long userId);

    interface SidebarCounts {
        long getDocuments();
        long getFavorites();
        long getShared();
        long getTrash();
    }
}
