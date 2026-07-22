package com.ops.policy.model;

import com.ops.common.EnvType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_freeze_calendar")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FreezeCalendar {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Enumerated(EnumType.STRING)
    private EnvType env;

    private String name;
    private Instant startAt;
    private Instant endAt;
    private boolean active;
}
