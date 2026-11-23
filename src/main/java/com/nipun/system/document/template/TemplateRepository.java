package com.nipun.system.document.template;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TemplateRepository extends JpaRepository<Template, Long>, JpaSpecificationExecutor<Template> {

    Optional<Template> findByIdAndOwnerId(long id, Long ownerId);

    Optional<Template> findByIdAndOwnerIsNull(long id);

    Optional<Template> findFirstByTitleAndOwnerIsNullOrderByIdAsc(String title);

    @Query("select t from document_templates t where t.id = :id and (t.owner is null or t.owner.id = :userId)")
    Optional<Template> findVisibleById(@Param("id") long id, @Param("userId") Long userId);
}
