package com.ops.alert.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_alert_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String fingerprint;
    private String alertName;
    private String severity;
    private String serviceKey;
    private String status; // FIRING, CLAIMED, RESOLVED, CLOSED
    @Column(length = 4000)
    private String labelsJson;
    @Column(length = 4000)
    private String annotationsJson;
    private String claimedBy;
    private String note;
    private Instant startsAt;
    private Instant endsAt;
    private Instant updatedAt;

    @PrePersist
    void pre() {
        Instant now = Instant.now();
        if (updatedAt == null) updatedAt = now;
        if (status == null) status = "FIRING";
    }
}
