package com.ops.audit.repo;

import com.ops.audit.model.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditEventRepository extends JpaRepository<AuditEvent, String>, JpaSpecificationExecutor<AuditEvent> {
    Page<AuditEvent> findByActorContainingIgnoreCase(String actor, Pageable pageable);
    Page<AuditEvent> findByTicketId(String ticketId, Pageable pageable);
    Page<AuditEvent> findByResourceId(String resourceId, Pageable pageable);
}
