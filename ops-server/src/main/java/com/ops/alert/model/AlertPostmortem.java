package com.ops.alert.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_alert_postmortem")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertPostmortem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String alertId;
    private String ticketId;
    private String summary;
    private String rootCause;
    private String actionItems;
    private String createdBy;
    private Instant createdAt;

    @PrePersist
    void pre() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
