package com.ops.oncall.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_oncall_schedule")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OncallSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, unique = true)
    private String groupName;

    /** comma-separated usernames in rotation order */
    @Column(nullable = false)
    private String members;

    private String primaryUser;
    private String backupUser;
    private String channel; // feishu/wecom/email
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
