package com.ops.ticket.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "ops_ticket_execution")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketExecution {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String ticketId;

    private int attempt;
    private String idempotencyKey;
    private String status;
    @Column(length = 8000)
    private String requestJson;
    @Column(length = 8000)
    private String responseJson;
    private String externalId;
    private Instant startedAt;
    private Instant finishedAt;
}
