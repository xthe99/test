package com.ops.audit.service;

import com.ops.audit.model.AuditEvent;
import com.ops.audit.repo.AuditEventRepository;
import com.ops.auth.security.OpsUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditEventRepository repo;

    public void record(String action, String resourceType, String resourceId, String ticketId,
                       String before, String after, String result) {
        AuditEvent event = AuditEvent.builder()
                .actor(currentActor())
                .action(action)
                .resourceType(resourceType)
                .resourceId(resourceId)
                .ticketId(ticketId)
                .beforeJson(before)
                .afterJson(after)
                .requestId(java.util.UUID.randomUUID().toString())
                .ip(currentIp())
                .result(result)
                .build();
        repo.save(event);
    }

    public Page<AuditEvent> search(String actor, String ticketId, String resourceId, int page, int size) {
        PageRequest pr = PageRequest.of(page, size);
        if (ticketId != null && !ticketId.isBlank()) return repo.findByTicketId(ticketId, pr);
        if (resourceId != null && !resourceId.isBlank()) return repo.findByResourceId(resourceId, pr);
        if (actor != null && !actor.isBlank()) return repo.findByActorContainingIgnoreCase(actor, pr);
        return repo.findAll(pr);
    }

    private String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof OpsUserDetails d) {
            return d.getUsername();
        }
        return "system";
    }

    private String currentIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return "";
            HttpServletRequest req = attrs.getRequest();
            return req.getRemoteAddr();
        } catch (Exception e) {
            return "";
        }
    }
}
