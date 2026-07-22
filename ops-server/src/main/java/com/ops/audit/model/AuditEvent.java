package com.ops.audit.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_audit_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String actor;
    private String action;
    private String resourceType;
    private String resourceId;
    private String ticketId;
    @Column(length = 8000)
    private String beforeJson;
    @Column(length = 8000)
    private String afterJson;
    private String requestId;
    private String ip;
    private String result;
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
