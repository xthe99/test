package com.ops.cmdb.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ops_service")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OpsService {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(unique = true, nullable = false)
    private String serviceKey;

    @Column(nullable = false)
    private String displayName;

    private String owners; // comma separated
    private String oncallGroup;
    private String repo;
    private String artifact;
    private String healthPath;
    private String labelsJson;
    private Integer expectedReplicas;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceStatus status;

    private Instant createdAt;
    private Instant updatedAt;

    @OneToMany(mappedBy = "service", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @Builder.Default
    private List<ServiceBinding> bindings = new ArrayList<>();

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (status == null) status = ServiceStatus.ACTIVE;
        if (healthPath == null) healthPath = "/actuator/health";
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
