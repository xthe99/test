package com.ops.ticket.model;

import com.ops.common.EnvType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_config_snapshot")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    private String serviceId;
    private String ticketId;
    @Enumerated(EnumType.STRING)
    private EnvType env;
    private String dataId;
    private String groupName;
    private String namespace;
    private Long version;
    @Column(length = 8000)
    private String content;
    private Instant createdAt;

    @PrePersist
    void pre() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
