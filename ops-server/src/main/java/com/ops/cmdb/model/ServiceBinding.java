package com.ops.cmdb.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ops.common.EnvType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "ops_service_binding",
        uniqueConstraints = @UniqueConstraint(columnNames = {"service_id", "env", "bindingType"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceBinding {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id")
    @JsonIgnore
    private OpsService service;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EnvType env;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BindingType bindingType;

    /** JSON payload for external ids */
    @Column(nullable = false, length = 4000)
    private String refJson;
}
