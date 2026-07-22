package com.ops.ticket.model;

import com.ops.common.EnvType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_change_ticket")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChangeTicket {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(unique = true, nullable = false)
    private String ticketNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChangeType changeType;

    @Column(nullable = false)
    private String serviceId;

    private String serviceKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EnvType env;

    @Enumerated(EnumType.STRING)
    private RiskLevel riskLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketState state;

    @Column(length = 8000)
    private String payloadJson;

    private String title;
    private String rollbackPlan;
    private boolean freezeExempt;
    private String createdBy;
    private String approver;
    private String rejectReason;
    private String lastError;
    private String externalRef;
    private String idempotencyKey;
    private int executionAttempt;

    private Instant createdAt;
    private Instant updatedAt;
    private Instant closedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (state == null) state = TicketState.DRAFT;
        if (riskLevel == null) riskLevel = RiskLevel.L2;
        if (executionAttempt == 0) executionAttempt = 0;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
