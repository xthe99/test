package com.ops.alert.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_alert_silence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertSilence {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String serviceKey;
    private String matcher; // e.g. alertname=HighErrorRate
    private String reason;
    private String createdBy;
    private Instant startsAt;
    private Instant endsAt;
    private boolean active;

    @PrePersist
    void pre() {
        if (startsAt == null) startsAt = Instant.now();
        active = true;
    }
}
