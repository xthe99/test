package com.ops.auth.model;

import com.ops.common.EnvType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ops_resource_grant",
        uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "serviceId", "env", "permission"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResourceGrant {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String userId;

    /** * means all services */
    @Column(nullable = false)
    private String serviceId;

    /** null means all envs */
    @Enumerated(EnumType.STRING)
    private EnvType env;

    /** READ / WRITE / APPROVE */
    @Column(nullable = false)
    private String permission;
}
